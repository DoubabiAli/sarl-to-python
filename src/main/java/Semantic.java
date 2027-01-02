import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Analyse sémantique.
 * La syntaxe est correcte ; on vérifie maintenant le SENS : noms déclarés, doublons, types...
 * On le fait en 2 passes pour qu'un agent puisse en créer un autre déclaré plus bas dans le fichier.
 *
 * Niveau 2 (PR 0d, Membre 3) : chaque corps de handler est vérifié par checkBlock, qui ouvre une
 * portée et appelle checkStatement sur chaque instruction. Le type de chaque expression est noté
 * dans TypeInfo, que le PythonGenerator relit (par exemple pour choisir append ou add).
 */
public final class Semantic {

    private final Diagnostics diag;
    private final TypeInfo info;
    /** La portée globale (les agents) : gardée pour checkSpawn, appelé depuis checkStatement. */
    private SymbolTable global;
    /** La portée de l'agent en cours (champs et méthodes) : pour this.x et f(1). */
    private SymbolTable agentMembers;
    /** Ce que return doit renvoyer dans le corps en cours : void dans un handler ou une méthode sans type. */
    private SyntaxTree.TypeRef currentReturnType = Types.VOID;

    public Semantic(Diagnostics diag, TypeInfo info) {
        this.diag = diag;
        this.info = info;
    }

    public Semantic(Diagnostics diag) {
        this(diag, new TypeInfo());
    }

    public void analyze(SyntaxTree.ProgramNode program) {
        global = new SymbolTable(null);

        // MEMBER 4 : Validate imports
        for (SyntaxTree.ImportDecl node : program.imports()) {
            checkImport(node);
        }

        // Passe 1 (MEMBRE 1) : déclarer tous les agents
        for (SyntaxTree.AgentNode agent : program.agents()) {
            declareGlobal(agent.name(), "agent", agent);
        }

        // Niveau 4 : tout déclarer avant de vérifier les corps, pour accepter une déclaration écrite plus bas
        for (SyntaxTree.EventDecl event : program.events()) {
            declareEvent(event);                                                     // Membre 1
        }
        for (SyntaxTree.CapacityDecl capacity : program.capacities()) {
            declareCapacity(capacity);                                               // Membre 4
        }
        for (SyntaxTree.SkillDecl skill : program.skills()) {
            declareSkill(skill);                                                     // Membre 4
        }
        for (SyntaxTree.SkillDecl skill : program.skills()) {
            checkSkill(skill);                                                       // Membre 4
        }

        // Passe 2 : vérifier le contenu de chaque agent
        for (SyntaxTree.AgentNode agent : program.agents()) {
            checkAgent(agent, global);
        }
    }

    // =====================================================================================
    //  PR 0d (Membre 3) : parcours d'un agent, des blocs et des instructions
    // =====================================================================================

    // IA : parcours écrit avec l'aide de Claude, relu et expliqué par Ali (Membre 3)
    private void checkAgent(SyntaxTree.AgentNode agent, SymbolTable global) {
        checkInitialize(agent);       // MEMBRE 3 : au plus UN on Initialize par agent
        checkDestroy(agent);          // MEMBRE 4 : au plus UN on Destroy par agent

        SymbolTable agentScope = global.openContext();
        agentMembers = agentScope;

        // Passe A (MEMBRE 1) : déclarer champs et méthodes de l'agent dans sa portée
        declareMembers(agent, agentScope);
        checkEventHandlers(agent);    // MEMBRE 3, niveau 4 : au plus UN handler par événement
        for (SyntaxTree.Node member : agent.members()) {
            if (member instanceof SyntaxTree.UsesNode) {
                checkUses((SyntaxTree.UsesNode) member);                             // Membre 4, niveau 4
            }
        }

        // Passe B : vérifier chaque corps (méthodes et handlers). checkStatement vérifie aussi les spawn
        // (MEMBRE 2 : checkSpawn), y compris ceux qui sont dans un if ou un while.
        for (SyntaxTree.Node member : agent.members()) {
            if (member instanceof SyntaxTree.InitializeNode) {
                checkBlock(((SyntaxTree.InitializeNode) member).body(), agentScope);
            } else if (member instanceof SyntaxTree.DestroyNode) {
                SyntaxTree.DestroyNode destroy = (SyntaxTree.DestroyNode) member;
                if (destroy.guard() != null) {
                    typeOf(destroy.guard(), agentScope); // [true] / [false]
                }
                checkBlock(destroy.body(), agentScope);
            } else if (member instanceof SyntaxTree.MethodDecl) {
                checkMethod((SyntaxTree.MethodDecl) member, agentScope);                // Membre 1
            } else if (member instanceof SyntaxTree.EventHandler) {
                checkEventHandler((SyntaxTree.EventHandler) member, agentScope);        // Membre 3, niveau 4
            }
        }
    }

    /** Un bloc { ... } ouvre une portée : une variable déclarée dedans n'existe plus après. */
    private void checkBlock(List<SyntaxTree.Statement> body, SymbolTable scope) {
        SymbolTable inner = scope.openContext();
        for (SyntaxTree.Statement statement : body) {
            checkStatement(statement, inner);
        }
    }

    /** Aiguillage : une méthode par sorte d'instruction, chacune chez son propriétaire. */
    private void checkStatement(SyntaxTree.Statement statement, SymbolTable scope) {
        if (statement instanceof SyntaxTree.InfoStatement) {
            checkInfo((SyntaxTree.InfoStatement) statement, scope);
        } else if (statement instanceof SyntaxTree.SpawnStatement) {
            for (SyntaxTree.Expression argument : ((SyntaxTree.SpawnStatement) statement).arguments()) {
                requireValue(typeOf(argument, scope), argument);
            }
            checkSpawn(statement, global);                                          // Membre 2
        } else if (statement instanceof SyntaxTree.KillMeStatement) {
            // rien à vérifier                                                       // Membre 4
        } else if (statement instanceof SyntaxTree.EmitStatement) {
            checkEmit((SyntaxTree.EmitStatement) statement, scope);                 // Membre 2, niveau 4
        } else if (statement instanceof SyntaxTree.SetSkillStatement) {
            checkSetSkill((SyntaxTree.SetSkillStatement) statement);                // Membre 4, niveau 4
        } else if (statement instanceof SyntaxTree.VarDecl) {
            checkVarDecl((SyntaxTree.VarDecl) statement, scope);                    // Membre 1
        } else if (statement instanceof SyntaxTree.Assign) {
            checkAssign((SyntaxTree.Assign) statement, scope);                      // Membre 1
        } else if (statement instanceof SyntaxTree.ExprStatement) {
            checkExprStatement((SyntaxTree.ExprStatement) statement, scope);        // Membre 2
        } else if (statement instanceof SyntaxTree.ReturnStatement) {
            checkReturn((SyntaxTree.ReturnStatement) statement, scope);             // Membre 2
        } else if (statement instanceof SyntaxTree.IfStatement) {
            checkIf((SyntaxTree.IfStatement) statement, scope);                     // Membre 3
        } else if (statement instanceof SyntaxTree.WhileStatement) {
            checkWhile((SyntaxTree.WhileStatement) statement, scope);               // Membre 3
        } else {
            diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, statement.line(), statement.column(),
                    "vérification non écrite pour " + statement.getClass().getSimpleName());
        }
    }

    /** info(...) : une valeur simple ; une collection est refusée (affichage différent en Python). */
    private void checkInfo(SyntaxTree.InfoStatement statement, SymbolTable scope) {
        SyntaxTree.TypeRef type = typeOf(statement.message(), scope);
        if (requireValue(type, statement.message()) && type != null
                && (Types.isList(type) || Types.isSet(type) || Types.isMap(type))) {
            diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, statement.message().line(),
                    statement.message().column(), "info(...) n'accepte pas une collection");
        }
    }

    // =====================================================================================
    //  MEMBRE 1 (PROVISOIRE) : déclarations, affectations, noms, valeurs
    //  Écrit par le Membre 3 avec les noms du contrat pour pouvoir avancer ; à remplacer par la PR du
    //  Membre 1. IA : écrit avec l'aide de Claude.
    // =====================================================================================

    /**
     * Passe A : déclare d'abord les méthodes (une méthode peut en appeler une écrite plus bas), puis les
     * champs dans l'ordre (la valeur d'un champ ne peut utiliser que les champs écrits avant lui).
     */
    private void declareMembers(SyntaxTree.AgentNode agent, SymbolTable agentScope) {
        for (SyntaxTree.Node member : agent.members()) {
            if (member instanceof SyntaxTree.MethodDecl) {
                declareMethod((SyntaxTree.MethodDecl) member, agentScope);
            }
        }
        for (SyntaxTree.Node member : agent.members()) {
            if (member instanceof SyntaxTree.VarDecl) {
                SyntaxTree.VarDecl field = (SyntaxTree.VarDecl) member;
                if (agentScope.getLocal(field.name()) != null) {
                    reportDuplicateMember(field.name(), field);
                    continue; // on garde la première déclaration
                }
                declareVariable(field, agentScope, "field");
            }
        }
    }

    private void declareMethod(SyntaxTree.MethodDecl method, SymbolTable agentScope) {
        if (agentScope.getLocal(method.name()) != null) {
            reportDuplicateMember(method.name(), method);
            return;
        }
        List<SyntaxTree.TypeRef> parameterTypes = new ArrayList<>();
        for (SyntaxTree.Param param : method.params()) {
            checkType(param.type());
            parameterTypes.add(param.type());
        }
        SyntaxTree.TypeRef returnType = method.returnType() == null ? Types.VOID : method.returnType();
        if (!Types.isVoid(returnType)) checkType(returnType);
        agentScope.declare(method.name(), new SymbolTable.Symbol(method.name(), "method", method.line(),
                method.column(), null, false, new SymbolTable.MethodSignature(parameterTypes, returnType)));
    }

    private void reportDuplicateMember(String name, SyntaxTree.Node node) {
        diag.report(Diagnostics.Code.DUPLICATE_DECLARATION, node.line(), node.column(),
                name + " est déjà déclaré dans cet agent (champ ou méthode)");
    }

    /** Vérifie le corps d'une méthode : une portée pour les paramètres, puis checkBlock pour le corps. */
    private void checkMethod(SyntaxTree.MethodDecl method, SymbolTable agentScope) {
        SymbolTable parameters = agentScope.openContext();
        for (SyntaxTree.Param param : method.params()) {
            if (parameters.getLocal(param.name()) != null) {
                diag.report(Diagnostics.Code.DUPLICATE_DECLARATION, param.line(), param.column(),
                        "le paramètre " + param.name() + " est déclaré deux fois");
            }
            parameters.declare(param.name(), new SymbolTable.Symbol(param.name(), "param", param.line(),
                    param.column(), param.type(), false)); // un paramètre ne se réaffecte pas
        }
        currentReturnType = method.returnType() == null ? Types.VOID : method.returnType();
        checkBlock(method.body(), parameters);
        if (!Types.isVoid(currentReturnType) && !alwaysReturns(method.body())) {
            diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, method.line(), method.column(),
                    "la méthode " + method.name() + " doit finir par return sur tous ses chemins");
        }
        currentReturnType = Types.VOID;
    }

    /** Vrai si le corps finit toujours par return : dernière instruction return, ou if ET else qui retournent. */
    private static boolean alwaysReturns(List<SyntaxTree.Statement> body) {
        if (body.isEmpty()) return false;
        SyntaxTree.Statement last = body.get(body.size() - 1);
        if (last instanceof SyntaxTree.IfStatement) {
            SyntaxTree.IfStatement node = (SyntaxTree.IfStatement) last;
            return alwaysReturns(node.thenBody()) && alwaysReturns(node.elseBody());
        }
        return last instanceof SyntaxTree.ReturnStatement;
    }

    /** Le type écrit par l'utilisateur fait-il partie du sous-ensemble (contrat §2) ? */
    private void checkType(SyntaxTree.TypeRef type) {
        int expected;
        switch (type.name()) {
            case "int": case "double": case "boolean": case "String":
            case "Integer": case "Double": case "Boolean":
                expected = 0; break;
            case "List": case "ArrayList": case "Set": case "HashSet":
                expected = 1; break;
            case "Map": case "HashMap": case "TreeMap":
                expected = 2; break;
            default:
                diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, type.line(), type.column(),
                        "type non supporté : " + type);
                return;
        }
        if (type.arguments().size() != expected) {
            diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, type.line(), type.column(),
                    type.name() + " attend " + expected + " type(s) entre < et >");
            return;
        }
        for (SyntaxTree.TypeRef argument : type.arguments()) {
            checkType(argument);
        }
    }

    /** Variable locale : Python n'a qu'une portée par méthode, donc pas deux fois le même nom (contrat §5). */
    private void checkVarDecl(SyntaxTree.VarDecl decl, SymbolTable scope) {
        SymbolTable.Symbol existing = scope.get(decl.name());
        if (existing != null && ("local".equals(existing.kind()) || "param".equals(existing.kind()))) {
            diag.report(Diagnostics.Code.DUPLICATE_DECLARATION, decl.line(), decl.column(),
                    "la variable " + decl.name() + " est déjà déclarée");
        }
        declareVariable(decl, scope, "local"); // un local peut masquer un champ
    }

    /** Commun aux champs ("field") et aux variables locales ("local") : vérifie type et valeur, puis déclare. */
    private void declareVariable(SyntaxTree.VarDecl decl, SymbolTable scope, String kind) {
        if (decl.type() != null) checkType(decl.type());
        SyntaxTree.TypeRef valueType = null;
        if (decl.init() != null) {
            valueType = typeOf(decl.init(), scope);
            if (!requireValue(valueType, decl.init())) valueType = null;
        } else if (!decl.mutable()) {
            diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, decl.line(), decl.column(),
                    "val " + decl.name() + " doit recevoir une valeur");
        }
        SyntaxTree.TypeRef type = decl.type();
        if (type != null && valueType != null && !Types.isAssignable(type, valueType)) {
            diag.report(Diagnostics.Code.TYPE_MISMATCH, decl.init().line(), decl.init().column(),
                    "impossible de mettre un " + valueType + " dans " + decl.name() + " : " + type);
        }
        if (type == null) type = valueType;
        if (type == null && decl.init() == null) {
            diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, decl.line(), decl.column(),
                    "type non déductible pour " + decl.name() + " : écrire son type ou une valeur");
        }
        scope.declare(decl.name(), new SymbolTable.Symbol(decl.name(), kind, decl.line(), decl.column(),
                type, decl.mutable()));
        info.setKind(decl, kind);
    }

    private void checkAssign(SyntaxTree.Assign assign, SymbolTable scope) {
        SyntaxTree.TypeRef valueType = typeOf(assign.value(), scope);
        boolean hasValue = requireValue(valueType, assign.value());
        SyntaxTree.Expression target = assign.target(); // x ou this.x : garanti par le Parser
        SymbolTable.Symbol symbol = target instanceof SyntaxTree.FieldRef
                ? resolveField((SyntaxTree.FieldRef) target)
                : resolveName((SyntaxTree.VariableRef) target, scope);
        if (symbol == null) return;
        if (!symbol.mutable()) {
            diag.report(Diagnostics.Code.IMMUTABLE_ASSIGNMENT, target.line(), target.column(),
                    symbol.lexeme() + ("param".equals(symbol.kind())
                            ? " est un paramètre : on ne peut pas le modifier"
                            : " est déclaré avec val : on ne peut pas le modifier"));
        }
        if (hasValue && symbol.type() != null && valueType != null
                && !Types.isAssignable(symbol.type(), valueType)) {
            diag.report(Diagnostics.Code.TYPE_MISMATCH, assign.value().line(), assign.value().column(),
                    "impossible de mettre un " + valueType + " dans " + symbol.lexeme() + " : " + symbol.type());
        }
    }

    /** Cherche un nom ; null (et UNKNOWN_SYMBOL) s'il n'est pas déclaré. */
    private SymbolTable.Symbol resolveName(SyntaxTree.VariableRef ref, SymbolTable scope) {
        SymbolTable.Symbol symbol = scope.get(ref.name());
        if (symbol == null || "agent".equals(symbol.kind()) || "method".equals(symbol.kind())) {
            diag.report(Diagnostics.Code.UNKNOWN_SYMBOL, ref.line(), ref.column(),
                    "nom inconnu : " + ref.name());
            return null;
        }
        info.setKind(ref, symbol.kind());
        return symbol;
    }

    /** void (add, put) n'a pas de valeur : l'utiliser comme valeur est refusé. Retourne false dans ce cas. */
    private boolean requireValue(SyntaxTree.TypeRef type, SyntaxTree.Node node) {
        if (Types.isVoid(type)) {
            diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, node.line(), node.column(),
                    "pas de valeur ici : add, put et une méthode sans type de retour s'utilisent"
                            + " seulement comme instruction");
            return false;
        }
        return true;
    }

    // =====================================================================================
    //  MEMBRE 2 : types des expressions, appels, return, instruction-expression
    //  Noms et aiguillages de la PR 0c du Membre 2. IA : écrit avec l'aide de Claude, à relire et à
    //  expliquer par le Membre 2.
    // =====================================================================================

    /** f(1) ou liste.add(1) comme instruction : le Parser garantit déjà que c'est un appel. */
    private void checkExprStatement(SyntaxTree.ExprStatement statement, SymbolTable scope) {
        typeOf(statement.expression(), scope); // void accepté ici : c'est une instruction
    }

    /** Compare la valeur renvoyée avec le type de retour de la méthode en cours (void dans un handler). */
    private void checkReturn(SyntaxTree.ReturnStatement statement, SymbolTable scope) {
        if (statement.value() == null) {
            if (!Types.isVoid(currentReturnType)) {
                mismatch(statement, "return doit renvoyer un " + currentReturnType);
            }
            return;
        }
        SyntaxTree.TypeRef type = typeOf(statement.value(), scope);
        if (!requireValue(type, statement.value()) || type == null) return; // erreur déjà signalée
        if (Types.isVoid(currentReturnType)) {
            mismatch(statement.value(), "return avec une valeur dans un handler ou une méthode sans type de retour");
        } else if (!Types.isAssignable(currentReturnType, type)) {
            mismatch(statement.value(), "return doit renvoyer un " + currentReturnType + " (trouvé " + type + ")");
        }
    }

    /** f(a, b) : la méthode existe, bon nombre d'arguments, bons types. Retourne son type de retour. */
    private SyntaxTree.TypeRef checkCall(SyntaxTree.Call call, SymbolTable scope) {
        List<SyntaxTree.TypeRef> types = new ArrayList<>();
        boolean ok = true;
        for (SyntaxTree.Expression argument : call.arguments()) {
            SyntaxTree.TypeRef type = typeOf(argument, scope);
            if (!requireValue(type, argument) || type == null) ok = false;
            types.add(type);
        }
        // on cherche dans la portée de l'AGENT : une variable locale du même nom ne cache pas la méthode
        SymbolTable.Symbol method = agentMembers.getLocal(call.name());
        if (method == null || !"method".equals(method.kind())) {
            diag.report(Diagnostics.Code.UNKNOWN_SYMBOL, call.line(), call.column(),
                    "méthode inconnue : " + call.name());
            return null;
        }
        info.setKind(call, "method");
        List<SyntaxTree.TypeRef> expected = method.signature().paramTypes();
        if (types.size() != expected.size()) {
            diag.report(Diagnostics.Code.WRONG_ARGUMENT_COUNT, call.line(), call.column(),
                    call.name() + " attend " + expected.size() + " argument(s) (trouvé " + types.size() + ")");
        } else if (ok) {
            for (int i = 0; i < types.size(); i++) {
                if (!Types.isAssignable(expected.get(i), types.get(i))) {
                    mismatch(call.arguments().get(i), call.name() + " attend un " + expected.get(i)
                            + " (trouvé " + types.get(i) + ")");
                }
            }
        }
        return method.signature().returnType();
    }

    /** this.x : cherche le champ dans la portée de l'agent ; null (et UNKNOWN_SYMBOL) s'il n'existe pas. */
    private SymbolTable.Symbol resolveField(SyntaxTree.FieldRef ref) {
        SymbolTable.Symbol field = agentMembers.getLocal(ref.name());
        if (field == null || !"field".equals(field.kind())) {
            diag.report(Diagnostics.Code.UNKNOWN_SYMBOL, ref.line(), ref.column(),
                    "champ inconnu : this." + ref.name());
            return null;
        }
        return field;
    }

    /** Le type d'une expression (null si inconnu : l'erreur est déjà signalée). Noté dans TypeInfo. */
    private SyntaxTree.TypeRef typeOf(SyntaxTree.Expression expression, SymbolTable scope) {
        SyntaxTree.TypeRef type = computeType(expression, scope);
        info.setType(expression, type);
        return type;
    }

    private SyntaxTree.TypeRef computeType(SyntaxTree.Expression e, SymbolTable scope) {
        if (e instanceof SyntaxTree.StringLiteral) return Types.STRING;
        if (e instanceof SyntaxTree.NumberLiteral) {
            return ((SyntaxTree.NumberLiteral) e).text().contains(".") ? Types.DOUBLE : Types.INT;
        }
        if (e instanceof SyntaxTree.BooleanLiteral) return Types.BOOLEAN;
        if (e instanceof SyntaxTree.VariableRef) {
            SymbolTable.Symbol symbol = resolveName((SyntaxTree.VariableRef) e, scope);
            return symbol == null ? null : symbol.type();
        }
        if (e instanceof SyntaxTree.FieldRef) {
            SymbolTable.Symbol field = resolveField((SyntaxTree.FieldRef) e);
            return field == null ? null : field.type();
        }
        if (e instanceof SyntaxTree.OccurrenceField) {
            return typeOfOccurrenceField((SyntaxTree.OccurrenceField) e);            // Membre 2, niveau 4
        }
        if (e instanceof SyntaxTree.Call) return checkCall((SyntaxTree.Call) e, scope);
        if (e instanceof SyntaxTree.BinaryOp) return typeOfBinary((SyntaxTree.BinaryOp) e, scope);
        if (e instanceof SyntaxTree.UnaryOp) return typeOfUnary((SyntaxTree.UnaryOp) e, scope);
        if (e instanceof SyntaxTree.MemberCall) return typeOfMemberCall((SyntaxTree.MemberCall) e, scope);
        if (e instanceof SyntaxTree.ListLiteral) {
            return typeOfCollectionLiteral(((SyntaxTree.ListLiteral) e).elements(), "ImmutableList", scope);
        }
        if (e instanceof SyntaxTree.SetLiteral) {
            return typeOfCollectionLiteral(((SyntaxTree.SetLiteral) e).elements(), "ImmutableSet", scope);
        }
        if (e instanceof SyntaxTree.MapLiteral) {
            return typeOfMapLiteral((SyntaxTree.MapLiteral) e, scope);
        }
        if (e instanceof SyntaxTree.NewObject) return typeOfNew((SyntaxTree.NewObject) e, scope);
        diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, e.line(), e.column(),
                "type non calculé pour " + e.getClass().getSimpleName());
        return null;
    }

    private SyntaxTree.TypeRef typeOfBinary(SyntaxTree.BinaryOp node, SymbolTable scope) {
        SyntaxTree.TypeRef left = typeOf(node.left(), scope);
        SyntaxTree.TypeRef right = typeOf(node.right(), scope);
        if (!requireValue(left, node.left()) || !requireValue(right, node.right())) return null;
        if (left == null || right == null) return null;
        switch (node.op()) {
            case "+":
                if (Types.isString(left) && Types.isString(right)) return Types.STRING;
                if (Types.isNumeric(left) && Types.isNumeric(right)) return numericResult(left, right);
                return mismatch(node, "'+' attend deux nombres ou deux String (pas " + left + " et " + right + ")");
            case "-":
            case "*":
            case "/":
                if (Types.isNumeric(left) && Types.isNumeric(right)) return numericResult(left, right);
                return mismatch(node, "'" + node.op() + "' attend deux nombres");
            case "<":
            case ">":
            case "<=":
            case ">=":
                if (Types.isNumeric(left) && Types.isNumeric(right)) return Types.BOOLEAN;
                return mismatch(node, "'" + node.op() + "' compare deux nombres");
            case "==":
            case "!=":
                if ((Types.isNumeric(left) && Types.isNumeric(right))
                        || Types.isAssignable(left, right) || Types.isAssignable(right, left)) {
                    return Types.BOOLEAN;
                }
                return mismatch(node, "'" + node.op() + "' compare deux valeurs du même type");
            case "&&":
            case "||":
                if (Types.isBoolean(left) && Types.isBoolean(right)) return Types.BOOLEAN;
                return mismatch(node, "'" + node.op() + "' attend deux boolean");
            default:
                diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, node.line(), node.column(),
                        "opérateur non supporté : " + node.op());
                return null;
        }
    }

    private SyntaxTree.TypeRef typeOfUnary(SyntaxTree.UnaryOp node, SymbolTable scope) {
        SyntaxTree.TypeRef operand = typeOf(node.operand(), scope);
        if (!requireValue(operand, node.operand()) || operand == null) return null;
        if (node.op().equals("!")) {
            return Types.isBoolean(operand) ? Types.BOOLEAN : mismatch(node, "'!' attend un boolean");
        }
        return Types.isNumeric(operand) ? Types.unbox(operand) : mismatch(node, "'-' attend un nombre");
    }

    private static SyntaxTree.TypeRef numericResult(SyntaxTree.TypeRef left, SyntaxTree.TypeRef right) {
        return Types.isInt(left) && Types.isInt(right) ? Types.INT : Types.DOUBLE;
    }

    private SyntaxTree.TypeRef mismatch(SyntaxTree.Node node, String message) {
        diag.report(Diagnostics.Code.TYPE_MISMATCH, node.line(), node.column(), message);
        return null;
    }

    /** receveur.méthode(...) : le type du receveur décide qui vérifie (contrat §6). */
    private SyntaxTree.TypeRef typeOfMemberCall(SyntaxTree.MemberCall call, SymbolTable scope) {
        SyntaxTree.TypeRef receiver = typeOf(call.receiver(), scope);
        if (!requireValue(receiver, call.receiver()) || receiver == null) return null;
        if (Types.isList(receiver) || Types.isSet(receiver)) {
            return typeOfListSetCall(call, receiver, scope);                         // Membre 3
        }
        if (Types.isMap(receiver)) {
            return typeOfMapCall(call, receiver, scope);                             // Membre 4
        }
        diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, call.line(), call.column(),
                "méthode " + call.name() + " non supportée sur le type " + receiver);
        return null;
    }

    // =====================================================================================
    //  MEMBRE 3 : if / while, collections List et Set
    // =====================================================================================

    // IA : écrit avec l'aide de Claude, relu et expliqué par Ali (Membre 3)
    private void checkIf(SyntaxTree.IfStatement node, SymbolTable scope) {
        checkCondition(node.condition(), "if", scope);
        checkBlock(node.thenBody(), scope);   // chaque corps ouvre sa propre portée
        checkBlock(node.elseBody(), scope);
    }

    // IA : écrit avec l'aide de Claude, relu et expliqué par Ali (Membre 3)
    private void checkWhile(SyntaxTree.WhileStatement node, SymbolTable scope) {
        checkCondition(node.condition(), "while", scope);
        checkBlock(node.body(), scope);
    }

    /** La condition d'un if / while, ou la garde d'un handler, doit être un boolean (if (1) {...} est refusé). */
    private void checkCondition(SyntaxTree.Expression condition, String keyword, SymbolTable scope) {
        SyntaxTree.TypeRef type = typeOf(condition, scope);
        if (requireValue(type, condition) && type != null && !Types.isBoolean(type)) {
            diag.report(Diagnostics.Code.TYPE_MISMATCH, condition.line(), condition.column(),
                    (keyword.equals("garde") ? "la garde" : "la condition d'un " + keyword) + " doit être un boolean (trouvé " + type + ")");
        }
    }

    /**
     * #[a, b] -> ImmutableList<T> ; #{a, b} -> ImmutableSet<T>, où T est le type du premier élément.
     * Les littéraux SARL sont immuables : on peut les lire, pas y ajouter (contrat §5).
     */
    // IA : écrit avec l'aide de Claude, relu et expliqué par Ali (Membre 3)
    private SyntaxTree.TypeRef typeOfCollectionLiteral(List<SyntaxTree.Expression> elements, String kind,
                                                       SymbolTable scope) {
        SyntaxTree.TypeRef elementType = null;
        boolean ok = true;
        for (SyntaxTree.Expression element : elements) {
            SyntaxTree.TypeRef type = typeOf(element, scope);
            if (!requireValue(type, element) || type == null) {
                ok = false;
            } else if (elementType == null) {
                elementType = type;
            } else if (!Types.isAssignable(elementType, type)) {
                diag.report(Diagnostics.Code.TYPE_MISMATCH, element.line(), element.column(),
                        "tous les éléments doivent avoir le même type (" + elementType + " attendu, trouvé "
                                + type + ")");
                ok = false;
            }
        }
        return ok && elementType != null ? Types.of(kind, elementType) : null;
    }

    /** new ArrayList<T>() et new HashSet<T>() ; les maps sont vérifiées par le Membre 4. */
    // IA : écrit avec l'aide de Claude, relu et expliqué par Ali (Membre 3)
    private SyntaxTree.TypeRef typeOfNew(SyntaxTree.NewObject node, SymbolTable scope) {
        SyntaxTree.TypeRef type = node.type();
        switch (type.name()) {
            case "ArrayList":
            case "HashSet":
                if (type.arguments().size() != 1) {
                    diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, node.line(), node.column(),
                            "new " + type.name() + " demande un type d'élément : new " + type.name() + "<T>()");
                    return null;
                }
                if (!node.arguments().isEmpty()) {
                    diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, node.line(), node.column(),
                            "new " + type.name() + "<T>() s'écrit sans argument");
                    return null;
                }
                return type;
            case "HashMap":
            case "TreeMap":
                return typeOfNewMap(node, scope);                                    // Membre 4
            default:
                diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, node.line(), node.column(),
                        "new " + type.name() + " n'est pas supporté");
                return null;
        }
    }

    /**
     * Opérations sur une liste ou un ensemble : add, get, size, contains (contrat, table de la fiche).
     * Retourne le type du résultat (void pour add), ou null si erreur.
     */
    // IA : écrit avec l'aide de Claude, relu et expliqué par Ali (Membre 3)
    private SyntaxTree.TypeRef typeOfListSetCall(SyntaxTree.MemberCall call, SyntaxTree.TypeRef receiver,
                                                 SymbolTable scope) {
        boolean list = Types.isList(receiver);
        SyntaxTree.TypeRef element = Types.elementType(receiver);
        switch (call.name()) {
            case "add":
                if (Types.isImmutableLiteral(receiver)) {
                    diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, call.line(), call.column(),
                            "littéral immuable : add impossible, utiliser new " + (list ? "ArrayList" : "HashSet")
                                    + "<T>()");
                    return null;
                }
                if (!checkArguments(call, 1, element, scope)) return null;
                return Types.VOID;
            case "get":
                if (!list) {
                    diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, call.line(), call.column(),
                            "get est réservé à List");
                    return null;
                }
                if (!checkArguments(call, 1, Types.INT, scope)) return null;
                return element;
            case "size":
                if (!checkArguments(call, 0, null, scope)) return null;
                return Types.INT;
            case "contains":
                if (!checkArguments(call, 1, element, scope)) return null;
                return Types.BOOLEAN;
            default:
                diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, call.line(), call.column(),
                        "méthode " + call.name() + " non supportée sur " + (list ? "List" : "Set")
                                + " (seules add, get, size, contains)");
                return null;
        }
    }

    /** Vérifie le nombre d'arguments (WRONG_ARGUMENT_COUNT) et leur type (TYPE_MISMATCH). */
    private boolean checkArguments(SyntaxTree.MemberCall call, int expected, SyntaxTree.TypeRef argumentType,
                                   SymbolTable scope) {
        boolean ok = true;
        for (SyntaxTree.Expression argument : call.arguments()) {
            SyntaxTree.TypeRef type = typeOf(argument, scope);
            if (!requireValue(type, argument)) {
                ok = false;
            } else if (expected == 1 && argumentType != null && type != null
                    && !Types.isAssignable(argumentType, type)) {
                diag.report(Diagnostics.Code.TYPE_MISMATCH, argument.line(), argument.column(),
                        call.name() + " attend un " + argumentType + " (trouvé " + type + ")");
                ok = false;
            }
        }
        if (call.arguments().size() != expected) {
            diag.report(Diagnostics.Code.WRONG_ARGUMENT_COUNT, call.line(), call.column(),
                    call.name() + " attend " + expected + " argument" + (expected > 1 ? "s" : "")
                            + " (trouvé " + call.arguments().size() + ")");
            ok = false;
        }
        return ok;
    }

    // =====================================================================================
    //  MEMBRE 4 : maps (squelettes de la PR 0)
    // =====================================================================================

    // IA : implémentation avec l'aide de ChatGPT (Membre 4).
    private SyntaxTree.TypeRef typeOfMapCall(SyntaxTree.MemberCall call, SyntaxTree.TypeRef receiver,
                                             SymbolTable scope) {
        if (receiver.arguments().size() != 2) {
            diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, call.line(), call.column(),
                    "une map doit déclarer deux types K et V");
            return null;
        }
        SyntaxTree.TypeRef key = receiver.arguments().get(0);
        SyntaxTree.TypeRef value = receiver.arguments().get(1);
        switch (call.name()) {
            case "put":
                if (Types.isImmutableLiteral(receiver)) {
                    diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, call.line(), call.column(),
                            "littéral immuable : put impossible");
                    return null;
                }
                return checkMapArguments(call, scope, key, value) ? Types.VOID : null;
            case "get":
                return checkMapArguments(call, scope, key) ? value : null;
            case "containsKey":
                return checkMapArguments(call, scope, key) ? Types.BOOLEAN : null;
            case "size":
                return checkMapArguments(call, scope) ? Types.INT : null;
            default:
                diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, call.line(), call.column(),
                        receiver.name().equals("TreeMap") ?
                                "opération TreeMap non supportée : peut dépendre de l'ordre trié (" + call.name() + ")" :
                                "opération de map non supportée : " + call.name());
                return null;
        }
    }

    private boolean checkMapArguments(SyntaxTree.MemberCall call, SymbolTable scope,
                                      SyntaxTree.TypeRef... expected) {
        if (call.arguments().size() != expected.length) {
            diag.report(Diagnostics.Code.WRONG_ARGUMENT_COUNT, call.line(), call.column(),
                    call.name() + " attend " + expected.length + " argument(s)");
            return false;
        }
        boolean ok = true;
        for (int i = 0; i < expected.length; i++) {
            SyntaxTree.Expression arg = call.arguments().get(i);
            SyntaxTree.TypeRef type = typeOf(arg, scope);
            if (!requireValue(type, arg) || type == null) {
                ok = false;
            } else if (!Types.isAssignable(expected[i], type)) {
                diag.report(Diagnostics.Code.TYPE_MISMATCH, arg.line(), arg.column(),
                        "type attendu " + expected[i] + ", trouvé " + type);
                ok = false;
            }
        }
        return ok;
    }

    private boolean validMapKey(SyntaxTree.TypeRef key, SyntaxTree.Node node) {
        if (Types.isList(key) || Types.isSet(key) || Types.isMap(key)) {
            diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, node.line(), node.column(),
                    "une collection ne peut pas servir de clé de map");
            return false;
        }
        return true;
    }

    private SyntaxTree.TypeRef typeOfMapLiteral(SyntaxTree.MapLiteral node, SymbolTable scope) {
        SyntaxTree.TypeRef keyType = null;
        SyntaxTree.TypeRef valueType = null;
        boolean ok = true;
        for (SyntaxTree.MapEntry entry : node.entries()) {
            SyntaxTree.TypeRef key = typeOf(entry.key(), scope);
            SyntaxTree.TypeRef value = typeOf(entry.value(), scope);
            boolean validKey = requireValue(key, entry.key()) && key != null;
            boolean validValue = requireValue(value, entry.value()) && value != null;
            if (!validKey || !validValue) { ok = false; continue; }
            if (!validMapKey(key, entry.key())) ok = false;
            if (keyType == null) {
                keyType = key;
                valueType = value;
            } else if (!Types.isAssignable(keyType, key) || !Types.isAssignable(valueType, value)) {
                diag.report(Diagnostics.Code.TYPE_MISMATCH, entry.line(), entry.column(),
                        "types de clé/valeur incompatibles avec la première paire");
                ok = false;
            }
        }
        return ok && keyType != null ? Types.of("ImmutableMap", keyType, valueType) : null;
    }

    private SyntaxTree.TypeRef typeOfNewMap(SyntaxTree.NewObject node, SymbolTable scope) {
        SyntaxTree.TypeRef type = node.type();
        if (type.arguments().size() != 2 || !node.arguments().isEmpty()) {
            diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, node.line(), node.column(),
                    "écrire new " + type.name() + "<K,V>() sans argument");
            return null;
        }
        return validMapKey(type.arguments().get(0), node) ? type : null;
    }

    private void checkImport(SyntaxTree.ImportDecl node) {

        String name = node.qualifiedName();

        if (name.equals("java.util.*")) {
            return;
        }

        if (!TranslationRegistry.isSupported(name)) {
            diag.report(
                    Diagnostics.Code.UNSUPPORTED_FEATURE,
                    node.line(),
                    node.column(),
                    "Unsupported import: " + name
            );
        }
    }

    // =====================================================================================
    //  NIVEAU 4 : données partagées et squelette (contrat du niveau 4, §5)
    // =====================================================================================

    /** Événements déclarés, par nom : rempli par declareEvent (Membre 1), lu par les Membres 2 et 3. */
    private final Map<String, SyntaxTree.EventDecl> events = new HashMap<>();
    /** La portée des champs de chaque événement : remplie par le Membre 1, lue par le Membre 2. */
    private final Map<String, SymbolTable> eventFields = new HashMap<>();
    /** L'événement du handler en cours, null ailleurs : mis par le Membre 3, lu par le Membre 2. */
    private SyntaxTree.EventDecl currentEvent;
    /** Capacités et skills déclarés, par nom (Membre 4). */
    private final Map<String, SyntaxTree.CapacityDecl> capacities = new HashMap<>();
    private final Map<String, SyntaxTree.SkillDecl> skills = new HashMap<>();

    /** Déclare un agent, un événement, une capacité ou un skill ; false si le nom est déjà pris. */
    private boolean declareGlobal(String name, String kind, SyntaxTree.Node node) {
        if (global.getLocal(name) != null) {
            diag.report(Diagnostics.Code.DUPLICATE_DECLARATION, node.line(), node.column(),
                    "le nom " + name + " est déclaré plusieurs fois");
            return false;
        }
        if (name.equals("Agent") || name.equals("Event") || name.equals("Skill")) {
            diag.report(Diagnostics.Code.DUPLICATE_DECLARATION, node.line(), node.column(),
                    "le nom " + name + " est déjà pris par le runtime");
            return false;
        }
        global.declare(name, new SymbolTable.Symbol(name, kind, node.line(), node.column()));
        return true;
    }

    /** Déclare l'événement et ses champs ; remplit events et eventFields. */
    private void declareEvent(SyntaxTree.EventDecl event) {
        // TODO Membre 1
    }

    /** emit(new Ping(1)) : l'événement existe, bons arguments. */
    private void checkEmit(SyntaxTree.EmitStatement statement, SymbolTable scope) {
        // TODO Membre 2
    }

    /** occurrence.value : le type du champ de currentEvent. */
    private SyntaxTree.TypeRef typeOfOccurrenceField(SyntaxTree.OccurrenceField node) {
        // TODO Membre 2
        return null;
    }

    /** Au plus un handler par événement et par agent. */
    private void checkEventHandlers(SyntaxTree.AgentNode agent) {
        Set<String> handled = new HashSet<>();
        for (SyntaxTree.Node member : agent.members()) {
            if (member instanceof SyntaxTree.EventHandler) {
                String event = ((SyntaxTree.EventHandler) member).eventName();
                if (!handled.add(event)) { // add renvoie false si le nom est déjà dans l'ensemble
                    diag.report(Diagnostics.Code.DUPLICATE_HANDLER, member.line(), member.column(),
                            "on " + event + " est déclaré plusieurs fois dans l'agent " + agent.name());
                }
            }
        }
        // def on_Ping() et on Ping donneraient deux méthodes Python du même nom
        for (SyntaxTree.Node member : agent.members()) {
            if (member instanceof SyntaxTree.MethodDecl) {
                String name = ((SyntaxTree.MethodDecl) member).name();
                if (name.startsWith("on_") && handled.contains(name.substring(3))) {
                    diag.report(Diagnostics.Code.DUPLICATE_DECLARATION, member.line(), member.column(),
                            "le nom " + name + " est déjà pris par on " + name.substring(3));
                }
            }
        }
    }

    /** on Ping [garde] { ... } : l'événement existe, la garde est un boolean, le corps est correct. */
    private void checkEventHandler(SyntaxTree.EventHandler handler, SymbolTable agentScope) {
        currentEvent = events.get(handler.eventName());
        if (currentEvent == null) {
            diag.report(Diagnostics.Code.UNKNOWN_SYMBOL, handler.line(), handler.column(),
                    "événement inconnu : " + handler.eventName());
            return;
        }
        if (handler.guard() != null) {
            checkCondition(handler.guard(), "garde", agentScope);
        }
        checkBlock(handler.body(), agentScope);
        currentEvent = null; // occurrence.x n'existe plus après le handler
    }

    /** Déclare la capacité ; remplit capacities. */
    private void declareCapacity(SyntaxTree.CapacityDecl capacity) {
        // TODO Membre 4
    }

    /** Déclare le skill ; remplit skills. */
    private void declareSkill(SyntaxTree.SkillDecl skill) {
        // TODO Membre 4
    }

    /** Le skill écrit toutes les fonctions de sa capacité ; chaque corps est correct. */
    private void checkSkill(SyntaxTree.SkillDecl skill) {
        // TODO Membre 4
    }

    /** uses Calc : la capacité est intégrée ou déclarée. */
    private void checkUses(SyntaxTree.UsesNode node) {
        // TODO Membre 4
    }

    /** setSkill(new BasicCalc()) : le skill existe. */
    private void checkSetSkill(SyntaxTree.SetSkillStatement statement) {
        // TODO Membre 4
    }

    // =====================================================================================
    //  NIVEAU 1
    // =====================================================================================

    /**
     * MEMBRE 2 : vérifier que l'agent appelé par spawn existe.
     * IA : aide à l'implémentation de la vérification sémantique.
     */
    private void checkSpawn(
            SyntaxTree.Statement statement,
            SymbolTable global) {

        if (statement instanceof SyntaxTree.SpawnStatement) {
            SyntaxTree.SpawnStatement spawn = (SyntaxTree.SpawnStatement) statement;

            String agentName = spawn.agentType();

            if (global.get(agentName) == null) {
                diag.report(
                        Diagnostics.Code.UNKNOWN_AGENT_TYPE,
                        spawn.line(),
                        spawn.column(),
                        "Agent inconnu : " + agentName
                );
            }
        }
    }

    // member 3

    // IA : écrit avec l'aide de Claude, relu et expliqué par Ali (Membre 3)
    private void checkInitialize(SyntaxTree.AgentNode agent) {
        // Au plus UN on Initialize par agent : on signale à partir du deuxième.
        boolean found = false;
        for (SyntaxTree.Node member : agent.members()) {
            if (member instanceof SyntaxTree.InitializeNode) {
                SyntaxTree.InitializeNode init = (SyntaxTree.InitializeNode) member;
                if (found) {
                    diag.report(Diagnostics.Code.DUPLICATE_HANDLER, init.line(), init.column(),
                            "on Initialize est déclaré plusieurs fois dans l'agent " + agent.name());
                } else {
                    found = true;
                }
            }
        }
    }

    // member 4

    private void checkDestroy(SyntaxTree.AgentNode agent) {
        // Au plus UN on Destroy par agent : on signale à partir du deuxième.
        boolean found = false;
        for (SyntaxTree.Node member : agent.members()) {
            if (member instanceof SyntaxTree.DestroyNode) {
                SyntaxTree.DestroyNode destroy = (SyntaxTree.DestroyNode) member;
                if (found) {
                    diag.report(
                            Diagnostics.Code.DUPLICATE_HANDLER,
                            destroy.line(),
                            destroy.column(),
                            "on Destroy est déclaré plusieurs fois dans l'agent "
                                    + agent.name()
                    );
                } else {
                    found = true;
                }
            }
        }
    }

}

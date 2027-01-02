import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Générateur de code : parcourt l'arbre syntaxique et écrit le Python.
 * Les parseurs n'écrivent JAMAIS de Python ; ce fichier ne lit JAMAIS de tokens.
 *
 * Écrire le Python UNIQUEMENT avec line(...) : l'indentation est gérée par indent/dedent.
 * Les méthodes marquées « MEMBRE n » sont à écrire par ce membre.
 */
public final class PythonGenerator {

    private final Diagnostics diag;
    /** Ce que le Semantic a compris (types des expressions) : niveau 2, contrat §5. */
    private final TypeInfo info;
    private final StringBuilder out = new StringBuilder();
    private int indent = 0;

    public PythonGenerator(Diagnostics diag, TypeInfo info) {
        this.diag = diag;
        this.info = info;
    }

    public PythonGenerator(Diagnostics diag) {
        this(diag, new TypeInfo());
    }

    public String generate(SyntaxTree.ProgramNode program) {
        line("# Genere par le transpileur SARL -> Python. Ne pas modifier a la main.");
        // la ligne import ne change pas si le programme n'utilise ni événement ni skill
        String imported = "Agent";
        if (!program.events().isEmpty()) imported += ", Event";
        if (!program.skills().isEmpty()) imported += ", Skill";
        line("from sarl_runtime import " + imported);
        line("");
        line("");
        // niveau 4 : événements, puis skills, puis agents (une capacité ne produit aucune ligne)
        for (SyntaxTree.EventDecl event : program.events()) {
            generateEvent(event);                                                    // Membre 1
            line("");
            line("");
        }
        for (SyntaxTree.SkillDecl skill : program.skills()) {
            generateSkill(skill);                                                    // Membre 4
            line("");
            line("");
        }
        for (SyntaxTree.AgentNode agent : program.agents()) {
            generateAgent(agent);
            line("");
            line("");
        }
        return out.toString();
    }

    // =====================================================================================
    //  COMMUN / MEMBRE 1 : classe d'un agent
    // =====================================================================================

    private void generateAgent(SyntaxTree.AgentNode agent) {
        line("class " + agent.name() + "(Agent):");
        indent++;
        int bodyStart = out.length();
        generateConstructor(agent); // __init__, seulement si l'agent a des champs
        for (SyntaxTree.Node member : agent.members()) {
            int position = out.length();
            generateMember(member);
            boolean produced = out.length() > position;
            if (produced && position > bodyStart) {
                out.insert(position, "\n"); // ligne vide entre deux méthodes
            }
        }
        if (out.length() == bodyStart) {
            line("pass"); // agent vide
        }
        indent--;
    }

    private void generateMember(SyntaxTree.Node member) {
        if (member instanceof SyntaxTree.UsesNode) {
            // « uses Lifecycle » ne produit pas de code Python
        } else if (member instanceof SyntaxTree.InitializeNode) {
            generateInitialize((SyntaxTree.InitializeNode) member);
        } else if (member instanceof SyntaxTree.DestroyNode) {
            generateDestroy((SyntaxTree.DestroyNode) member);
        } else if (member instanceof SyntaxTree.VarDecl) {
            // champ : déjà écrit dans __init__ par generateConstructor (Membre 1)
        } else if (member instanceof SyntaxTree.MethodDecl) {
            generateMethod((SyntaxTree.MethodDecl) member);                          // Membre 1
        } else if (member instanceof SyntaxTree.EventHandler) {
            generateEventHandler((SyntaxTree.EventHandler) member);                  // Membre 3, niveau 4
        } else {
            diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, member.line(), member.column(),
                    "pas de génération Python pour " + member.getClass().getSimpleName());
        }
    }

    // =====================================================================================
    //  MEMBRE 3 : def on_initialize(self, occurrence):
    // =====================================================================================

    /** Doit écrire « def on_initialize(self, occurrence): » puis le corps (voir generateBlock). */
    private void generateInitialize(SyntaxTree.InitializeNode node) {
        // IA : écrit avec l'aide de Claude, relu et expliqué par Ali (Membre 3)
        line("def on_initialize(self, occurrence):");
        indent++;
        generateBlock(node.body()); // corps vide -> « pass »
        indent--;
    }

    // =====================================================================================
    //  MEMBRE 4 : def on_destroy(self, occurrence):  et  killMe
    // =====================================================================================


    /** Écrit « def on_destroy(self, occurrence): » ; avec une garde [true] ou [false], le corps passe sous un if. */
    private void generateDestroy(SyntaxTree.DestroyNode node) {

        // Refuse les gardes qu'on ne sait pas traduire (le Parser n'accepte déjà que true/false).
        if (node.guard() != null
                && !(node.guard() instanceof SyntaxTree.BooleanLiteral)) {

            diag.report(
                    Diagnostics.Code.UNSUPPORTED_FEATURE,
                    node.guard().line(),
                    node.guard().column(),
                    "garde de on Destroy non supportée"
            );
            return;
        }

        // Définition de la méthode Python
        line("def on_destroy(self, occurrence):");
        indent++;

        if (node.guard() == null) {
            // Cas 1 : pas de garde
            generateBlock(node.body());
        } else {
            // Cas 2 : garde [true] ou [false]
            SyntaxTree.BooleanLiteral guard = (SyntaxTree.BooleanLiteral) node.guard();
            line("if " + (guard.value() ? "True" : "False") + ":");
            indent++;
            generateBlock(node.body());
            indent--;
        }

        indent--;
    }


    /** killMe -> self.runtime.stop(self) */

    private void generateKillMe(SyntaxTree.KillMeStatement statement) {

        // killMe en SARL -> l'agent demande au runtime de l'arrêter.
        line("self.runtime.stop(self)");
    }


    // =====================================================================================
    //  MEMBRE 2 : spawn -> self.runtime.spawn(ChildAgent, *args, spawner=self)
    // =====================================================================================

    private void generateSpawn(SyntaxTree.SpawnStatement statement) {

        // IA : aide à la traduction de spawn SARL en Python

        // 1. Récupérer le nom de l'agent
        String agentType = statement.agentType();

        // 2. Construire l'appel Python
        StringBuilder python = new StringBuilder();

        python.append("self.runtime.spawn(");
        python.append(agentType);

        // 3. Ajouter les arguments dans leur ordre d'origine
        for (SyntaxTree.Expression arg : statement.arguments()) {
            python.append(", ");
            python.append(expression(arg));
        }

        // 4. Indiquer l'agent qui crée le nouvel agent
        python.append(", spawner=self)");

        // 5. Écrire la ligne Python générée
        line(python.toString());
    }


    // =====================================================================================
    //  COMMUN : blocs, instructions, expressions
    // =====================================================================================

    /** Écrit les instructions d'un corps de méthode ; un corps vide devient « pass ». */
    private void generateBlock(List<SyntaxTree.Statement> body) {
        if (body.isEmpty()) {
            line("pass");
            return;
        }
        for (SyntaxTree.Statement statement : body) {
            generateStatement(statement);
        }
    }

    private void generateStatement(SyntaxTree.Statement statement) {
        if (statement instanceof SyntaxTree.InfoStatement) {
            line("self.info(" + expression(((SyntaxTree.InfoStatement) statement).message()) + ")");
        } else if (statement instanceof SyntaxTree.SpawnStatement) {
            generateSpawn((SyntaxTree.SpawnStatement) statement);
        } else if (statement instanceof SyntaxTree.KillMeStatement) {
            generateKillMe((SyntaxTree.KillMeStatement) statement);
        } else if (statement instanceof SyntaxTree.EmitStatement) {
            generateEmit((SyntaxTree.EmitStatement) statement);                      // Membre 2, niveau 4
        } else if (statement instanceof SyntaxTree.SetSkillStatement) {
            generateSetSkill((SyntaxTree.SetSkillStatement) statement);              // Membre 4, niveau 4
        // PR 0d (niveau 2) : aiguillage vers la méthode de chaque membre (contrat §6)
        } else if (statement instanceof SyntaxTree.VarDecl) {
            generateVarDecl((SyntaxTree.VarDecl) statement);                         // Membre 1
        } else if (statement instanceof SyntaxTree.Assign) {
            generateAssign((SyntaxTree.Assign) statement);                           // Membre 1
        } else if (statement instanceof SyntaxTree.ExprStatement) {
            generateExprStatement((SyntaxTree.ExprStatement) statement);             // Membre 2
        } else if (statement instanceof SyntaxTree.ReturnStatement) {
            generateReturn((SyntaxTree.ReturnStatement) statement);                  // Membre 2
        } else if (statement instanceof SyntaxTree.IfStatement) {
            generateIf((SyntaxTree.IfStatement) statement, false);                   // Membre 3
        } else if (statement instanceof SyntaxTree.WhileStatement) {
            generateWhile((SyntaxTree.WhileStatement) statement);                    // Membre 3
        } else {
            diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, statement.line(), statement.column(),
                    "pas de génération Python pour " + statement.getClass().getSimpleName());
        }
    }

    /** Retourne le texte Python d'une expression. */
    private String expression(SyntaxTree.Expression expression) {
        if (expression instanceof SyntaxTree.StringLiteral) {
            return pythonString(((SyntaxTree.StringLiteral) expression).value());
        }
        if (expression instanceof SyntaxTree.NumberLiteral) return ((SyntaxTree.NumberLiteral) expression).text();
        if (expression instanceof SyntaxTree.BooleanLiteral) {
            return ((SyntaxTree.BooleanLiteral) expression).value() ? "True" : "False";
        }
        if (expression instanceof SyntaxTree.VariableRef) {
            String name = ((SyntaxTree.VariableRef) expression).name();
            return "field".equals(info.kindOf(expression)) ? "self." + memberName(name) : pyName(name);
        }
        // PR 0d (niveau 2) : aiguillage vers la méthode de chaque membre (contrat §6)
        if (expression instanceof SyntaxTree.FieldRef) {
            return "self." + memberName(((SyntaxTree.FieldRef) expression).name());      // Membre 2
        }
        if (expression instanceof SyntaxTree.OccurrenceField) {
            return generateOccurrenceField((SyntaxTree.OccurrenceField) expression);     // Membre 2, niveau 4
        }
        if (expression instanceof SyntaxTree.Call) return generateCall((SyntaxTree.Call) expression);
        if (expression instanceof SyntaxTree.BinaryOp) return generateBinary((SyntaxTree.BinaryOp) expression);
        if (expression instanceof SyntaxTree.UnaryOp) return generateUnary((SyntaxTree.UnaryOp) expression);
        if (expression instanceof SyntaxTree.MemberCall) {
            return generateMemberCall((SyntaxTree.MemberCall) expression);              // Membre 2
        }
        if (expression instanceof SyntaxTree.ListLiteral) {
            return generateListLiteral((SyntaxTree.ListLiteral) expression);            // Membre 3
        }
        if (expression instanceof SyntaxTree.SetLiteral) {
            return generateSetLiteral((SyntaxTree.SetLiteral) expression);              // Membre 3
        }
        if (expression instanceof SyntaxTree.MapLiteral) {
            return generateMapLiteral((SyntaxTree.MapLiteral) expression);
        }
        if (expression instanceof SyntaxTree.NewObject) {
            return generateNew((SyntaxTree.NewObject) expression);                      // Membre 3 (+ 4)
        }
        diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, expression.line(), expression.column(),
                "pas de génération Python pour " + expression.getClass().getSimpleName());
        return "None";
    }

    // =====================================================================================
    //  MEMBRE 1 (PROVISOIRE) : variables, affectations, noms
    //  Écrit par le Membre 3 avec les noms du contrat pour pouvoir avancer ; à remplacer par la PR du
    //  Membre 1. IA : écrit avec l'aide de Claude.
    // =====================================================================================

    /** Mots réservés de Python (+ self et occurrence, déjà pris dans les méthodes) : un nom SARL identique
     *  reçoit un « _ » à la fin (contrat §8). */
    private static final Set<String> PYTHON_KEYWORDS = new HashSet<>(Arrays.asList(
            "False", "None", "True", "and", "as", "assert", "async", "await", "break", "class", "continue",
            "def", "del", "elif", "else", "except", "finally", "for", "from", "global", "if", "import", "in",
            "is", "lambda", "nonlocal", "not", "or", "pass", "raise", "return", "try", "while", "with",
            "yield", "self", "occurrence"));

    private static String pyName(String name) {
        return PYTHON_KEYWORDS.contains(name) ? name + "_" : name;
    }

    /** Noms déjà pris par la classe Agent du runtime : un champ « state » écraserait l'état de l'agent. */
    private static final Set<String> AGENT_MEMBERS = new HashSet<>(Arrays.asList(
            "id", "parent_id", "state", "runtime", "info", "on_initialize", "on_destroy"));

    /** Le nom Python d'un champ ou d'une méthode (après « self. »). */
    private static String memberName(String name) {
        return AGENT_MEMBERS.contains(name) ? name + "_" : pyName(name);
    }

    /**
     * Les champs vont dans __init__, jamais au niveau de la classe : sinon une liste serait partagée
     * entre tous les agents (contrat §8). Un agent sans champ n'a pas de __init__.
     */
    private void generateConstructor(SyntaxTree.AgentNode agent) {
        boolean started = false;
        for (SyntaxTree.Node member : agent.members()) {
            if (!(member instanceof SyntaxTree.VarDecl)) continue;
            if (!started) {
                line("def __init__(self, runtime=None):");
                indent++;
                line("super().__init__(runtime)");
                started = true;
            }
            SyntaxTree.VarDecl field = (SyntaxTree.VarDecl) member;
            line("self." + memberName(field.name()) + " = " + initialValue(field));
        }
        if (started) indent--;
    }

    /** def nom(self, a, b): puis le corps. */
    private void generateMethod(SyntaxTree.MethodDecl method) {
        StringBuilder header = new StringBuilder("def " + memberName(method.name()) + "(self");
        for (SyntaxTree.Param param : method.params()) {
            header.append(", ").append(pyName(param.name()));
        }
        line(header.append("):").toString());
        indent++;
        generateBlock(method.body());
        indent--;
    }

    private void generateVarDecl(SyntaxTree.VarDecl decl) {
        line(pyName(decl.name()) + " = " + initialValue(decl));
    }

    /** La valeur écrite, ou celle par défaut : int 0, double 0.0, boolean False, sinon None (contrat §8). */
    private String initialValue(SyntaxTree.VarDecl decl) {
        if (decl.init() != null) return expression(decl.init());
        // pas de unbox : var x : Integer sans valeur vaut null en SARL, donc None
        String type = decl.type() == null ? "" : decl.type().name();
        return type.equals("int") ? "0" : type.equals("double") ? "0.0"
                : type.equals("boolean") ? "False" : "None";
    }

    private void generateAssign(SyntaxTree.Assign assign) {
        line(expression(assign.target()) + " = " + expression(assign.value()));
    }

    // =====================================================================================
    //  MEMBRE 2 : opérateurs, appels, return, instruction-expression
    //  Noms et aiguillages de la PR 0c du Membre 2. IA : écrit avec l'aide de Claude, à relire et à
    //  expliquer par le Membre 2.
    // =====================================================================================

    /** Priorité Python (plus grand = plus prioritaire) : or 1, and 2, not 3, comparaisons 4, + - 5, * / 6, -x 7. */
    private static final int ATOM = 9;

    private static int binaryPrecedence(String op) {
        switch (op) {
            case "||": return 1;
            case "&&": return 2;
            case "==": case "!=": case "<": case ">": case "<=": case ">=": return 4;
            case "+": case "-": return 5;
            default: return 6; // * /
        }
    }

    private int precedence(SyntaxTree.Expression e) {
        if (e instanceof SyntaxTree.BinaryOp) {
            SyntaxTree.BinaryOp b = (SyntaxTree.BinaryOp) e;
            return isIntDivision(b) ? ATOM : binaryPrecedence(b.op());   // int(a / b) est un appel
        }
        if (e instanceof SyntaxTree.UnaryOp) return ((SyntaxTree.UnaryOp) e).op().equals("!") ? 3 : 7;
        return ATOM;
    }

    private static boolean isComparison(SyntaxTree.Expression e) {
        return e instanceof SyntaxTree.BinaryOp && binaryPrecedence(((SyntaxTree.BinaryOp) e).op()) == 4;
    }

    /** SARL tronque la division entière vers zéro : int / int -> int(a / b) (contrat §8). */
    private boolean isIntDivision(SyntaxTree.BinaryOp b) {
        SyntaxTree.TypeRef left = info.typeOf(b.left());
        SyntaxTree.TypeRef right = info.typeOf(b.right());
        return b.op().equals("/") && left != null && right != null && Types.isInt(left) && Types.isInt(right);
    }

    private String generateBinary(SyntaxTree.BinaryOp b) {
        int p = binaryPrecedence(b.op());
        String left = expression(b.left());
        String right = expression(b.right());
        // parenthèses : opérande moins prioritaire, ou de même priorité à droite ;
        // une comparaison dans une comparaison toujours (en Python a < b < c est une chaîne)
        boolean comparison = p == 4;
        if (precedence(b.left()) < p || (comparison && isComparison(b.left()))) left = "(" + left + ")";
        if (precedence(b.right()) <= p || (comparison && isComparison(b.right()))) right = "(" + right + ")";
        if (isIntDivision(b)) return "int(" + left + " / " + right + ")";
        String op;
        switch (b.op()) {
            case "&&": op = "and"; break;
            case "||": op = "or"; break;
            default: op = b.op();
        }
        return left + " " + op + " " + right;
    }

    private String generateUnary(SyntaxTree.UnaryOp u) {
        String operand = expression(u.operand());
        if (precedence(u.operand()) != ATOM) operand = "(" + operand + ")";
        return u.op().equals("!") ? "not " + operand : "-" + operand;
    }

    /** f(1, 2) -> self.f(1, 2) : f est toujours une méthode de l'agent. */
    private String generateCall(SyntaxTree.Call call) {
        return "self." + memberName(call.name()) + "(" + joinExpressions(call.arguments()) + ")";
    }

    private void generateReturn(SyntaxTree.ReturnStatement statement) {
        line(statement.value() == null ? "return" : "return " + expression(statement.value()));
    }

    /** Un appel qui a une valeur (l.size(), l.get(0)...) : le type du receveur décide qui traduit. */
    private String generateMemberCall(SyntaxTree.MemberCall call) {
        SyntaxTree.TypeRef receiver = info.typeOf(call.receiver());
        if (receiver != null && (Types.isList(receiver) || Types.isSet(receiver))) {
            return generateListSetCall(call);                                        // Membre 3
        }
        if (receiver != null && Types.isMap(receiver)) {
            return generateMapCall(call);                                            // Membre 4
        }
        diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, call.line(), call.column(),
                "pas de génération Python pour l'appel " + call.name());
        return "None";
    }

    /** Une instruction-expression : add / put écrivent leur ligne eux-mêmes ; sinon on écrit l'expression. */
    private void generateExprStatement(SyntaxTree.ExprStatement statement) {
        SyntaxTree.Expression e = statement.expression();
        if (e instanceof SyntaxTree.MemberCall) {
            SyntaxTree.MemberCall call = (SyntaxTree.MemberCall) e;
            SyntaxTree.TypeRef receiver = info.typeOf(call.receiver());
            if (receiver != null && (Types.isList(receiver) || Types.isSet(receiver)) && call.name().equals("add")) {
                generateListSetStatement(call);                                      // Membre 3
                return;
            }
            if (receiver != null && Types.isMap(receiver) && call.name().equals("put")) {
                generateMapStatement(call);                                          // Membre 4
                return;
            }
        }
        line(expression(e));
    }

    // =====================================================================================
    //  MEMBRE 3 : if / while, collections List et Set
    // =====================================================================================

    /**
     * if condition:  ...  else: ...
     * Quand le else ne contient qu'un if (« else if » en SARL), on écrit elif : plus lisible.
     */
    // IA : écrit avec l'aide de Claude, relu et expliqué par Ali (Membre 3)
    private void generateIf(SyntaxTree.IfStatement node, boolean elif) {
        line((elif ? "elif " : "if ") + expression(node.condition()) + ":");
        indent++;
        generateBlock(node.thenBody());
        indent--;
        List<SyntaxTree.Statement> elseBody = node.elseBody();
        if (elseBody.size() == 1 && elseBody.get(0) instanceof SyntaxTree.IfStatement) {
            generateIf((SyntaxTree.IfStatement) elseBody.get(0), true);
        } else if (!elseBody.isEmpty()) {
            line("else:");
            indent++;
            generateBlock(elseBody);
            indent--;
        }
    }

    // IA : écrit avec l'aide de Claude, relu et expliqué par Ali (Membre 3)
    private void generateWhile(SyntaxTree.WhileStatement node) {
        line("while " + expression(node.condition()) + ":");
        indent++;
        generateBlock(node.body()); // corps vide -> pass
        indent--;
    }

    /** #[1, 2] -> [1, 2] */
    private String generateListLiteral(SyntaxTree.ListLiteral node) {
        return "[" + joinExpressions(node.elements()) + "]";
    }

    /** #{1, 2} -> {1, 2}  (jamais vide : #{} est refusé par le Parser, et {} serait un dictionnaire) */
    private String generateSetLiteral(SyntaxTree.SetLiteral node) {
        return "{" + joinExpressions(node.elements()) + "}";
    }

    private String joinExpressions(List<SyntaxTree.Expression> expressions) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < expressions.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(expression(expressions.get(i)));
        }
        return sb.toString();
    }

    /** new ArrayList<T>() -> []   new HashSet<T>() -> set()  (jamais {}, qui est un dictionnaire) */
    // IA : écrit avec l'aide de Claude, relu et expliqué par Ali (Membre 3)
    private String generateNew(SyntaxTree.NewObject node) {
        switch (node.type().name()) {
            case "ArrayList": return "[]";
            case "HashSet": return "set()";
            case "HashMap":
            case "TreeMap":
                return generateNewMap(node);                                         // Membre 4
            default:
                diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, node.line(), node.column(),
                        "pas de génération Python pour new " + node.type().name());
                return "None";
        }
    }

    /** Le receveur, entre parenthèses s'il n'est pas un atome (nom, appel, collection...). */
    private String receiver(SyntaxTree.MemberCall call) {
        String text = expression(call.receiver());
        return precedence(call.receiver()) == ATOM ? text : "(" + text + ")";
    }

    /** Appels qui ont une valeur : get(i) -> x[i], size() -> len(x), contains(e) -> (e in x). */
    // IA : écrit avec l'aide de Claude, relu et expliqué par Ali (Membre 3)
    private String generateListSetCall(SyntaxTree.MemberCall call) {
        String receiver = receiver(call);
        switch (call.name()) {
            case "get": return receiver + "[" + expression(call.arguments().get(0)) + "]";
            case "size": return "len(" + receiver + ")";
            case "contains": return "(" + expression(call.arguments().get(0)) + " in " + receiver + ")";
            default:
                diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, call.line(), call.column(),
                        "pas de génération Python pour " + call.name());
                return "None";
        }
    }

    /** L'instruction add : liste -> x.append(e), ensemble -> x.add(e). Le type vient de TypeInfo. */
    // IA : écrit avec l'aide de Claude, relu et expliqué par Ali (Membre 3)
    private void generateListSetStatement(SyntaxTree.MemberCall call) {
        boolean list = Types.isList(info.typeOf(call.receiver()));
        line(receiver(call) + (list ? ".append(" : ".add(") + expression(call.arguments().get(0)) + ")");
    }

    // =====================================================================================
    //  MEMBRE 4 : maps (squelettes de la PR 0)
    // =====================================================================================

    // IA : implémentation avec l'aide de ChatGPT (Membre 4).
    private String generateMapLiteral(SyntaxTree.MapLiteral node) {
        StringBuilder text = new StringBuilder("{");
        for (SyntaxTree.MapEntry entry : node.entries()) {
            if (text.length() > 1) text.append(", ");
            text.append(expression(entry.key())).append(": ").append(expression(entry.value()));
        }
        return text.append("}").toString();
    }

    private String generateMapCall(SyntaxTree.MemberCall call) {
        String target = receiver(call);
        switch (call.name()) {
            case "get": return target + ".get(" + expression(call.arguments().get(0)) + ")";
            case "size": return "len(" + target + ")";
            case "containsKey": return "(" + expression(call.arguments().get(0)) + " in " + target + ")";
            default:
                diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, call.line(), call.column(),
                        "opération de map non supportée : " + call.name());
                return "None";
        }
    }

    private void generateMapStatement(SyntaxTree.MemberCall call) {
        line(receiver(call) + "[" + expression(call.arguments().get(0)) + "] = "
                + expression(call.arguments().get(1)));
    }

    private String generateNewMap(SyntaxTree.NewObject node) {
        return "{}";
    }

    // =====================================================================================
    //  NIVEAU 4 : squelette (contrat du niveau 4, §5 et §6)
    // =====================================================================================

    /** class Ping(Event): avec un paramètre par champ sans valeur. */
    private void generateEvent(SyntaxTree.EventDecl event) {
        // TODO Membre 1
    }

    /** self.runtime.emit(Ping(1)) */
    private void generateEmit(SyntaxTree.EmitStatement statement) {
        // TODO Membre 2
    }

    /** occurrence.value */
    private String generateOccurrenceField(SyntaxTree.OccurrenceField node) {
        // TODO Membre 2
        return "None";
    }

    /** def on_Ping(self, occurrence): avec le corps sous un if s'il y a une garde. */
    private void generateEventHandler(SyntaxTree.EventHandler handler) {
        line("def on_" + handler.eventName() + "(self, occurrence):");
        indent++;
        if (handler.guard() == null) {
            generateBlock(handler.body());
        } else {
            line("if " + expression(handler.guard()) + ":");
            indent++;
            generateBlock(handler.body());
            indent--;
        }
        indent--;
    }

    /** class BasicCalc(Skill): avec capacity = "Calc" puis les fonctions. */
    private void generateSkill(SyntaxTree.SkillDecl skill) {
        // TODO Membre 4
    }

    /** self.set_skill(BasicCalc()) */
    private void generateSetSkill(SyntaxTree.SetSkillStatement statement) {
        // TODO Membre 4
    }

    /** self.get_skill("Calc").add(1, 2) : à appeler depuis generateCall. */
    private String generateCapacityCall(SyntaxTree.Call call) {
        // TODO Membre 4
        return "None";
    }

    private static String pythonString(String value) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : value.toCharArray()) {
            switch (c) { // Java 11 : switch classique
                case '\\': sb.append("\\\\"); break;
                case '"': sb.append("\\\""); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default: sb.append(c);
            }
        }
        return sb.append('"').toString();
    }

    /** Écrit une ligne de Python à l'indentation courante (4 espaces par niveau). */
    private void line(String text) {
        if (!text.isEmpty()) {
            out.append("    ".repeat(indent)).append(text);
        }
        out.append('\n');
    }
}

import java.util.ArrayList;
import java.util.List;

/**
 * Analyseur syntaxique par DESCENTE RÉCURSIVE :
 * une méthode par non-terminal de la grammaire (voir docs/GRAMMAIRE.md).
 * Chaque méthode lit ses tokens et RETOURNE le nœud de l'arbre correspondant
 *
 * Récupération d'erreurs : MODE PANIQUE. Après une erreur, on jette les
 * tokens jusqu'à un token de synchronisation = FIRST(A) ∪ FOLLOW(A) (voir synchronize()).
 *
 * Répartition : les méthodes marquées « MEMBRE n » sont à écrire par ce membre ;
 * le reste est commun. Ne touchez pas aux méthodes des autres.
 */
public final class Parser {

    /** Exception interne : l'erreur est DÉJÀ dans Diagnostics, elle sert juste à sortir de la méthode. */
    private static final class SyntaxError extends RuntimeException {
        private static final long serialVersionUID = 1L;

        SyntaxError() {
            super(null, null, false, false);
        }
    }

    private final List<Token> tokens;
    private final Diagnostics diag;
    private int pos = 0;

    public Parser(List<Token> tokens, Diagnostics diag) {
        this.tokens = tokens;
        this.diag = diag;
    }

    // =====================================================================================
    //  COMMUN / MEMBRE 1 : fichier et déclarations d'agents
    //  <program> → <agent> <program> | ε
    //  <agent>   → agent id { <members> }
    // =====================================================================================

    public SyntaxTree.ProgramNode parse() {
        Token first = peek();

        List<SyntaxTree.AgentNode> agents = new ArrayList<>();
        List<SyntaxTree.ImportDecl> imports = new ArrayList<>();

        // ----- Parse imports (Member 4, Levels 2-3)

        while (check(Tag.IMPORT)) {
            try {
                imports.add(parseImport());
            } catch (SyntaxError e) {
                synchronize(Tag.IMPORT, Tag.AGENT, Tag.EVENT, Tag.CAPACITY, Tag.SKILL);
            }
        }

        // ----- Agents (niveau 1), événements, capacités et skills (niveau 4)

        List<SyntaxTree.EventDecl> events = new ArrayList<>();
        List<SyntaxTree.CapacityDecl> capacities = new ArrayList<>();
        List<SyntaxTree.SkillDecl> skills = new ArrayList<>();

        while (!check(Tag.EOF)) {
            if (check(Tag.AGENT) || check(Tag.EVENT) || check(Tag.CAPACITY) || check(Tag.SKILL)) {
                int start = pos;
                try {
                    if (check(Tag.EVENT)) {
                        events.add(parseEvent());             // Membre 1
                    } else if (check(Tag.CAPACITY)) {
                        capacities.add(parseCapacity());      // Membre 4
                    } else if (check(Tag.SKILL)) {
                        skills.add(parseSkill());             // Membre 4
                    } else {
                        agents.add(parseAgent());
                    }
                } catch (SyntaxError e) {
                    if (pos == start) advance(); // garantit qu'on avance (pas de boucle infinie)
                    synchronize(Tag.AGENT, Tag.EVENT, Tag.CAPACITY, Tag.SKILL);
                }
            } else {
                Token t = advance();

                diag.report(
                        Diagnostics.Code.UNSUPPORTED_FEATURE,
                        t.line(),
                        t.column(),
                        "seules les déclarations agent, event, capacity et skill sont supportées "
                                + "après les imports (trouvé "
                                + describe(t) + ")"
                );

                synchronize(Tag.AGENT, Tag.EVENT, Tag.CAPACITY, Tag.SKILL);
            }
        }

        return new SyntaxTree.ProgramNode(
                imports,
                events,
                capacities,
                skills,
                agents,
                first.line(),
                first.column()
        );
    }

    private SyntaxTree.AgentNode parseAgent() {
        Token keyword = expect(Tag.AGENT, Diagnostics.Code.SYNTAX_ERROR, "'agent' attendu");
        Token name = expect(Tag.ID, Diagnostics.Code.MISSING_IDENTIFIER,
                "nom d'agent attendu après 'agent'");
        Token open = expect(Tag.LBRACE, Diagnostics.Code.MISSING_BRACE,
                "'{' attendu après le nom de l'agent");

        List<SyntaxTree.Node> members = new ArrayList<>();
        while (!check(Tag.RBRACE) && !check(Tag.EOF)) {
            int start = pos;
            try {
                members.add(parseMember());
            } catch (SyntaxError e) {
                if (pos == start) advance(); // garantit qu'on avance (pas de boucle infinie)
                // FIRST(member) ∪ FOLLOW(members) ; niveau 2 : un membre peut aussi commencer par var, val, def
                synchronize(Tag.ON, Tag.USES, Tag.VAR, Tag.VAL, Tag.DEF, Tag.RBRACE);
            }
        }
        if (!match(Tag.RBRACE)) {
            diag.report(Diagnostics.Code.MISSING_BRACE, open.line(), open.column(),
                    "l'accolade '{' de l'agent " + name.lexeme() + " n'est jamais fermée");
            throw new SyntaxError();
        }
        return new SyntaxTree.AgentNode(name.lexeme(), members, keyword.line(), keyword.column());
    }

    // =====================================================================================
    //  COMMUN : aiguillage des membres d'un agent
    //  <member>  → uses id <ids> | on <handler> | <vardecl> | <method>   (factorisation à gauche du « on »)
    //  <handler> → Initialize <block> | Destroy <guard> <block>
    // =====================================================================================

    private SyntaxTree.Node parseMember() {
        if (check(Tag.USES)) {
            return parseUses();
        }
        if (check(Tag.ON)) {
            Token on = advance();
            if (check(Tag.INITIALIZE)) {
                return parseInitialize(on);
            }
            if (check(Tag.DESTROY)) {
                return parseDestroy(on);
            }
            if (check(Tag.ID)) {
                return parseEventHandler(on); // niveau 4 : on Ping (Membre 3)
            }
            throw error(Diagnostics.Code.SYNTAX_ERROR, "nom d'événement attendu après 'on'");
        }
        // PR 0 (niveau 2) : champs et méthodes d'agent (Membre 1)
        if (check(Tag.VAR) || check(Tag.VAL)) {
            return parseVarDecl(); // même méthode que pour une variable locale
        }
        if (check(Tag.DEF)) {
            return parseMethod();
        }
        throw error(Diagnostics.Code.UNSUPPORTED_FEATURE, "membre d'agent non supporté");
    }

    // =====================================================================================
    //  MEMBRE 2 : uses Lifecycle  et  spawn(...)
    //  <uses> → uses id <ids>            <ids>  → , id <ids> | ε
    //  <spawn> → spawn ( typeof ( id ) <args> )     <args> → , <expr> <args> | ε
    // =====================================================================================

    /** Le token courant est USES. Doit retourner un UsesNode. */

    private SyntaxTree.Node parseUses() {

        // IA : aide à l'implémentation de uses Lifecycle

        // 1. Consommer le mot-clé USES
        Token keyword = advance();

        // 2. Créer une liste pour stocker les capacités
        List<String> capabilities = new ArrayList<>();

        // 3. Lire le premier nom de capacité
        Token first = expect(
                Tag.ID,
                Diagnostics.Code.SYNTAX_ERROR,
                "nom de capacité attendu après uses"
        );

        checkCapacity(first);
        capabilities.add(first.lexeme());

        // 4. Lire les autres capacités séparées par une virgule
        while (match(Tag.COMMA)) {
            Token next = expect(
                    Tag.ID,
                    Diagnostics.Code.SYNTAX_ERROR,
                    "nom de capacité attendu après la virgule"
            );

            checkCapacity(next);
            capabilities.add(next.lexeme());
        }

        // 5. Construire le noeud AST
        return new SyntaxTree.UsesNode(
                capabilities,
                keyword.line(),
                keyword.column()
        );
    }

    /** Capacités connues au niveau 1 (Lifecycle et Logging). Une autre donne UNSUPPORTED_FEATURE. */
    // IA : ajout de la vérification des capacités (relu par le Membre 2)
    private void checkCapacity(Token name) {
        if (!name.lexeme().equals("Lifecycle") && !name.lexeme().equals("Logging")) {
            diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, name.line(), name.column(),
                    "capacité non supportée : " + name.lexeme() + " (seules Lifecycle et Logging le sont)");
        }
    }

    /** Le token courant est SPAWN. Doit retourner un SpawnStatement. */
    private SyntaxTree.Statement parseSpawn() {
        
            // IA : analyse de la syntaxe spawn(typeof(Agent), arguments...)
            Token keyword = advance(); // Consomme SPAWN

            expect(Tag.LPAREN, Diagnostics.Code.MALFORMED_SPAWN,
                    "'(' attendu après spawn");

            expect(Tag.TYPEOF, Diagnostics.Code.MALFORMED_SPAWN,
                    "'typeof' attendu");

            expect(Tag.LPAREN, Diagnostics.Code.MALFORMED_SPAWN,
                    "'(' attendu après typeof");

            Token agent = expect(Tag.ID, Diagnostics.Code.MALFORMED_SPAWN,
                    "nom de l'agent attendu");

            expect(Tag.RPAREN, Diagnostics.Code.MALFORMED_SPAWN,
                    "')' attendu après le nom de l'agent");

            List<SyntaxTree.Expression> arguments = new ArrayList<>();

            while (match(Tag.COMMA)) {
                arguments.add(parseExpression());
            }

            expect(Tag.RPAREN, Diagnostics.Code.MALFORMED_SPAWN,
                    "')' attendu pour fermer spawn");

            match(Tag.SEMICOLON);

            return new SyntaxTree.SpawnStatement(
                    agent.lexeme(),
                    arguments,
                    keyword.line(),
                    keyword.column()
            );
        }



    // =====================================================================================
    //  MEMBRE 3 : on Initialize { ... }
    //  <handler> → Initialize <block>
    // =====================================================================================

    /**
     * Le token « on » vient d'être consommé ; le token courant est INITIALIZE.
     * Doit retourner un InitializeNode. Indices : consommer INITIALIZE, refuser un '[' (garde),
     * lire le corps avec parseBlock(), construire le nœud avec la position de « on ».
     */
    private SyntaxTree.Node parseInitialize(Token on) {
        // IA : écrit avec l'aide de Claude, relu et expliqué par Ali (Membre 3)
        advance(); // consomme INITIALIZE
        if (check(Tag.LBRACKET)) {
            // Level 1 : pas de garde « [condition] » sur on Initialize
            throw error(Diagnostics.Code.UNSUPPORTED_FEATURE,
                    "les handlers gardés [...] ne sont pas supportés");
        }
        List<SyntaxTree.Statement> body = parseBlock();
        return new SyntaxTree.InitializeNode(body, on.line(), on.column());
    }

    // =====================================================================================
    //  MEMBRE 4 : on Destroy [garde] { ... }  et  killMe
    //  <handler> → Destroy <guard> <block>    <guard> → [ true ] | [ false ] | ε    <killme> → killMe
    // =====================================================================================

// Lit un booléen (true ou false) : utilisé dans la garde [true] / [false] de on Destroy.

    private SyntaxTree.Expression parseBooleanExpression() {

        if (check(Tag.TRUE)) {
            Token token = advance();
            return new SyntaxTree.BooleanLiteral(
                    true,
                    token.line(),
                    token.column()
            );
        }

        if (check(Tag.FALSE)) {
            Token token = advance();
            return new SyntaxTree.BooleanLiteral(
                    false,
                    token.line(),
                    token.column()
            );
        }

        // Une garde qui n'est pas true/false (par exemple [x]) n'est pas supportée au niveau 1.
        throw error(
                Diagnostics.Code.UNSUPPORTED_FEATURE,
                "seules les gardes [true] et [false] sont supportées"
        );
    }



    /**
     * Le token « on » vient d'être consommé ; le token courant est DESTROY.
     * <handler> → Destroy <garde> <bloc>        <garde> → [ true ] | [ false ] | ε
     */
    private SyntaxTree.Node parseDestroy(Token on) {

        // The token "on" has already been consumed.
        // The current token is DESTROY.
        advance();

        // No guard by default
        SyntaxTree.Expression guard = null;

        // Optional guard: [condition]
        if (check(Tag.LBRACKET)) {

            advance(); // Consume [

            // Check for an empty guard []
            if (check(Tag.RBRACKET)) {
                throw error(
                        Diagnostics.Code.SYNTAX_ERROR,
                        "la garde ne peut pas être vide"
                );
            }

            // Read the condition inside [ ... ]
            guard = parseBooleanExpression();

            // Require the closing ]
            if (!check(Tag.RBRACKET)) {
                throw error(
                        Diagnostics.Code.SYNTAX_ERROR,
                        "']' attendu après la garde"
                );
            }

            advance(); // Consume ]
        }

        // The handler body must begin with {
        if (!check(Tag.LBRACE)) {
            throw error(
                    Diagnostics.Code.MISSING_BRACE,
                    "'{' attendu après on Destroy"
            );
        }

        // Read the instructions between { and }
        List<SyntaxTree.Statement> body = parseBlock();

        // Construct the AST node
        return new SyntaxTree.DestroyNode(
                guard,
                body,
                on.line(),
                on.column()
        );
    }


    /** Le token courant est KILLME. Doit retourner un KillMeStatement. */

    private SyntaxTree.Statement parseKillMe() {

        // Consume the killMe keyword
        Token token = advance();

        // Optional semicolon
        if (check(Tag.SEMICOLON)) {
            advance();
        }

        // Create the AST node
        return new SyntaxTree.KillMeStatement(
                token.line(),
                token.column()
        );
    }


    // =====================================================================================
    //  COMMUN : blocs, instructions, expressions
    //  <block>      → { <statements> }
    //  <statements> → <statement> <statements> | ε
    //  <statement>  → <info> | <spawn> | <killme>
    //  <info>       → info ( <expr> )
    //  <expr>       → string | number | id | true | false
    // =====================================================================================

    /** Lit « { instruction* } » et retourne les instructions dans l'ordre. À utiliser pour tout corps de handler. */
    private List<SyntaxTree.Statement> parseBlock() {
        Token open = expect(Tag.LBRACE, Diagnostics.Code.MISSING_BRACE, "'{' attendu pour ouvrir un bloc");
        List<SyntaxTree.Statement> body = new ArrayList<>();
        while (!check(Tag.RBRACE) && !check(Tag.EOF)) {
            int start = pos;
            try {
                body.add(parseStatement());
            } catch (SyntaxError e) {
                if (pos == start) advance();
                // FIRST(statement) ∪ FOLLOW(statements), mis à jour pour le niveau 2 (contrat §6)
                synchronize(Tag.INFO, Tag.SPAWN, Tag.KILLME, Tag.EMIT, Tag.SETSKILL, Tag.VAR, Tag.VAL,
                        Tag.IF, Tag.WHILE, Tag.RETURN, Tag.ID, Tag.THIS, Tag.RBRACE);
            }
        }
        if (!match(Tag.RBRACE)) {
            diag.report(Diagnostics.Code.MISSING_BRACE, open.line(), open.column(),
                    "l'accolade '{' de ce bloc n'est jamais fermée");
            throw new SyntaxError();
        }
        return body;
    }

    private SyntaxTree.Statement parseStatement() {
        if (check(Tag.INFO)) return parseInfo();
        if (check(Tag.SPAWN)) return parseSpawn();
        if (check(Tag.KILLME)) return parseKillMe();
        if (check(Tag.EMIT)) return parseEmit();                         // Membre 2, niveau 4
        if (check(Tag.SETSKILL)) return parseSetSkill();                 // Membre 4, niveau 4
        // PR 0 (niveau 2) : aiguillage écrit une fois pour toutes (contrat §6)
        if (check(Tag.VAR) || check(Tag.VAL)) return parseVarDecl();     // Membre 1
        if (check(Tag.IF)) return parseIf();                             // Membre 3
        if (check(Tag.WHILE)) return parseWhile();                       // Membre 3
        if (check(Tag.RETURN)) return parseReturn();                     // Membre 2
        if (check(Tag.ID) && UNSUPPORTED_STATEMENTS.contains(peek().lexeme())) throw unsupportedStatement();
        if (check(Tag.ID) || check(Tag.THIS)) return parseIdStatement(); // Membre 2
        throw error(Diagnostics.Code.UNSUPPORTED_FEATURE, "instruction non supportée");
    }

    /** Instructions SARL hors du sous-ensemble (contrat §2) : lues comme des ID par le Lexer. */
    private static final List<String> UNSUPPORTED_STATEMENTS =
            List.of("for", "switch", "do", "try", "throw", "break", "continue");

    /** Signale l'instruction, puis saute son mot-clé et ses parenthèses pour ne donner qu'une seule erreur. */
    // IA : écrit avec l'aide de Claude
    private SyntaxError unsupportedStatement() {
        SyntaxError err = error(Diagnostics.Code.UNSUPPORTED_FEATURE, "instruction SARL non supportée");
        advance();
        if (match(Tag.LPAREN)) {
            int depth = 1;
            while (depth > 0 && !check(Tag.EOF)) {
                Token t = advance();
                if (t.tag() == Tag.LPAREN) depth++;
                else if (t.tag() == Tag.RPAREN) depth--;
            }
        }
        return err;
    }

    private SyntaxTree.Statement parseInfo() {
        Token keyword = advance(); // info
        expect(Tag.LPAREN, Diagnostics.Code.SYNTAX_ERROR, "'(' attendu après 'info'");
        SyntaxTree.Expression message = parseExpression();
        expect(Tag.RPAREN, Diagnostics.Code.SYNTAX_ERROR, "')' attendu");
        match(Tag.SEMICOLON); // le ';' est facultatif en SARL
        return new SyntaxTree.InfoStatement(message, keyword.line(), keyword.column());
    }

    // =====================================================================================
    //  MEMBRE 1 (PROVISOIRE) : var / val, types, affectation, méthodes def
    //  <vardecl> → (var | val) id [ : <type> ] [ = <expr> ]
    //  <method>  → def id ( [ <param> { , <param> } ] ) [ : <type> ] <bloc>      <param> → id : <type>
    //  <type>    → id [ < <type> { , <type> } > ]
    //  Écrit par le Membre 3 avec les noms du contrat pour pouvoir avancer ; à remplacer par la PR du
    //  Membre 1. IA : écrit avec l'aide de Claude.
    // =====================================================================================

    private SyntaxTree.Statement parseVarDecl() {
        Token keyword = advance(); // var ou val
        boolean mutable = keyword.tag() == Tag.VAR;
        Token name = expect(Tag.ID, Diagnostics.Code.MISSING_IDENTIFIER,
                "nom de variable attendu après '" + keyword.lexeme() + "'");
        SyntaxTree.TypeRef type = null;
        if (match(Tag.COLON)) {
            type = parseType();
        }
        SyntaxTree.Expression init = null;
        if (match(Tag.ASSIGN)) {
            init = parseExpression();
        }
        match(Tag.SEMICOLON);
        return new SyntaxTree.VarDecl(mutable, name.lexeme(), type, init, keyword.line(), keyword.column());
    }

    /** int, String, List<Integer>, Map<String, List<Integer>> (« >> » donne deux GT : pas de problème). */
    private SyntaxTree.TypeRef parseType() {
        Token name = expect(Tag.ID, Diagnostics.Code.SYNTAX_ERROR, "nom de type attendu");
        List<SyntaxTree.TypeRef> arguments = new ArrayList<>();
        if (match(Tag.LT)) {
            do {
                arguments.add(parseType());
            } while (match(Tag.COMMA));
            expect(Tag.GT, Diagnostics.Code.SYNTAX_ERROR, "'>' attendu pour fermer les types génériques");
        }
        return new SyntaxTree.TypeRef(name.lexeme(), arguments, name.line(), name.column());
    }

    /** Le token courant est DEF. def nom(a : int, b : int) : int { ... } */
    private SyntaxTree.Node parseMethod() {
        Token keyword = advance(); // def
        Token name = expect(Tag.ID, Diagnostics.Code.MISSING_IDENTIFIER, "nom de méthode attendu après 'def'");
        if (check(Tag.LT)) {
            throw error(Diagnostics.Code.UNSUPPORTED_FEATURE, "méthode générique non supportée");
        }
        expect(Tag.LPAREN, Diagnostics.Code.SYNTAX_ERROR, "'(' attendu après le nom de la méthode");
        List<SyntaxTree.Param> params = new ArrayList<>();
        if (!check(Tag.RPAREN)) { // def f() { } : aucun paramètre
            do {
                Token param = expect(Tag.ID, Diagnostics.Code.MISSING_IDENTIFIER, "nom de paramètre attendu");
                expect(Tag.COLON, Diagnostics.Code.SYNTAX_ERROR,
                        "':' attendu : les paramètres sont typés (" + param.lexeme() + " : int)");
                params.add(new SyntaxTree.Param(param.lexeme(), parseType(), param.line(), param.column()));
            } while (match(Tag.COMMA));
        }
        expect(Tag.RPAREN, Diagnostics.Code.SYNTAX_ERROR, "')' attendu après les paramètres");
        SyntaxTree.TypeRef returnType = null;
        if (match(Tag.COLON)) {
            returnType = parseType();
        }
        List<SyntaxTree.Statement> body = parseBlock();
        return new SyntaxTree.MethodDecl(name.lexeme(), params, returnType, body,
                keyword.line(), keyword.column());
    }

    /** La cible est déjà lue ; le token courant est '='. */
    private SyntaxTree.Statement parseAssignRest(SyntaxTree.Expression target) {
        Token assign = advance(); // =
        if (!(target instanceof SyntaxTree.VariableRef) && !(target instanceof SyntaxTree.FieldRef)) {
            diag.report(Diagnostics.Code.SYNTAX_ERROR, target.line(), target.column(),
                    "on ne peut affecter qu'une variable ou un champ");
        }
        SyntaxTree.Expression value = parseExpression();
        match(Tag.SEMICOLON);
        return new SyntaxTree.Assign(target, value, assign.line(), assign.column());
    }

    // =====================================================================================
    //  MEMBRE 2 : expressions, appels, return, instructions qui commencent par un nom
    //  Une méthode par niveau de priorité, de la plus faible à la plus forte :
    //  <expr>   → <and> { || <and> }               <and> → <egal> { && <egal> }
    //  <egal>   → <comp> { (== | !=) <comp> }      <comp> → <add> { (< | > | <= | >=) <add> }
    //  <add>    → <mul> { (+ | -) <mul> }          <mul> → <unaire> { (* | /) <unaire> }
    //  <unaire> → (! | -) <unaire> | <postfixe>    <postfixe> → <primaire> { . id ( <args> ) }
    //  <primaire> → chaine | nombre | true | false | ( <expr> ) | <collection> | <new>
    //             | id [ ( <args> ) ] | this . id [ ( <args> ) ]
    //  <return>  → return [ <expr> ]
    //  Noms et aiguillages de la PR 0c du Membre 2. IA : écrit avec l'aide de Claude, à relire et à
    //  expliquer par le Membre 2.
    // =====================================================================================

    private SyntaxTree.Expression parseExpression() {
        SyntaxTree.Expression left = parseAnd();
        while (check(Tag.OR)) {
            Token op = advance();
            left = new SyntaxTree.BinaryOp("||", left, parseAnd(), op.line(), op.column());
        }
        return left;
    }

    private SyntaxTree.Expression parseAnd() {
        SyntaxTree.Expression left = parseEquality();
        while (check(Tag.AND)) {
            Token op = advance();
            left = new SyntaxTree.BinaryOp("&&", left, parseEquality(), op.line(), op.column());
        }
        return left;
    }

    private SyntaxTree.Expression parseEquality() {
        SyntaxTree.Expression left = parseComparison();
        while (check(Tag.EQ) || check(Tag.NEQ)) {
            Token op = advance();
            if (check(Tag.ASSIGN)) throw unsupportedOperator(op.lexeme() + "="); // === et !==
            left = new SyntaxTree.BinaryOp(op.lexeme(), left, parseComparison(), op.line(), op.column());
        }
        return left;
    }

    private SyntaxTree.Expression parseComparison() {
        SyntaxTree.Expression left = parseAdditive();
        while (check(Tag.LT) || check(Tag.GT) || check(Tag.LE) || check(Tag.GE)) {
            Token op = advance();
            left = new SyntaxTree.BinaryOp(op.lexeme(), left, parseAdditive(), op.line(), op.column());
        }
        return left;
    }

    private SyntaxTree.Expression parseAdditive() {
        SyntaxTree.Expression left = parseMultiplicative();
        while (check(Tag.PLUS) || check(Tag.MINUS)) {
            Token op = advance();
            left = new SyntaxTree.BinaryOp(op.lexeme(), left, parseMultiplicative(), op.line(), op.column());
        }
        return left;
    }

    private SyntaxTree.Expression parseMultiplicative() {
        SyntaxTree.Expression left = parseUnary();
        while (check(Tag.STAR) || check(Tag.SLASH)) {
            Token op = advance();
            if (op.tag() == Tag.STAR && check(Tag.STAR)) throw unsupportedOperator("**");
            left = new SyntaxTree.BinaryOp(op.lexeme(), left, parseUnary(), op.line(), op.column());
        }
        return left;
    }

    private SyntaxTree.Expression parseUnary() {
        if (check(Tag.NOT) || check(Tag.MINUS)) {
            Token op = advance();
            return new SyntaxTree.UnaryOp(op.lexeme(), parseUnary(), op.line(), op.column());
        }
        return parsePostfix();
    }

    /** a.methode(args) ; les appels s'enchaînent : a.b().c(). */
    private SyntaxTree.Expression parsePostfix() {
        SyntaxTree.Expression expression = parsePrimary();
        while (check(Tag.DOT)) {
            advance(); // .
            Token name = expect(Tag.ID, Diagnostics.Code.SYNTAX_ERROR, "nom de méthode attendu après '.'");
            if (!check(Tag.LPAREN)) {
                // l.size sans parenthèses : accepté en SARL, pas dans notre sous-ensemble (contrat §2)
                throw error(Diagnostics.Code.UNSUPPORTED_FEATURE,
                        "écrire " + name.lexeme() + "() avec des parenthèses");
            }
            advance(); // (
            List<SyntaxTree.Expression> arguments = parseArguments();
            expect(Tag.RPAREN, Diagnostics.Code.SYNTAX_ERROR, "')' attendu pour fermer l'appel");
            expression = new SyntaxTree.MemberCall(expression, name.lexeme(), arguments,
                    name.line(), name.column());
        }
        return expression;
    }

    /** Opérateurs SARL hors du sous-ensemble (contrat §2) : ===, !==, **, +=, ++, --... */
    private SyntaxError unsupportedOperator(String operator) {
        return error(Diagnostics.Code.UNSUPPORTED_FEATURE, "opérateur " + operator + " non supporté");
    }

    private SyntaxTree.Expression parsePrimary() {
        Token t = peek();
        // constructions SARL valides, mais hors du sous-ensemble (contrat §2)
        if (check(Tag.ID) && t.lexeme().equals("null")) {
            SyntaxError err = error(Diagnostics.Code.UNSUPPORTED_FEATURE, "null n'est pas supporté");
            advance(); // sinon la reprise s'arrête sur null (un ID) et signale deux fois la même erreur
            throw err;
        }
        if (check(Tag.LBRACKET)) throw error(Diagnostics.Code.UNSUPPORTED_FEATURE, "lambda non supportée");
        if (check(Tag.IF)) {
            throw error(Diagnostics.Code.UNSUPPORTED_FEATURE, "if utilisé comme valeur non supporté");
        }
        if (match(Tag.STRING)) return new SyntaxTree.StringLiteral(t.lexeme(), t.line(), t.column());
        if (match(Tag.NUMBER)) return new SyntaxTree.NumberLiteral(t.lexeme(), t.line(), t.column());
        if (check(Tag.TRUE) || check(Tag.FALSE)) return parseBooleanExpression();
        if (match(Tag.ID)) {
            if (check(Tag.LPAREN)) return parseCall(t); // f(1, 2)
            return new SyntaxTree.VariableRef(t.lexeme(), t.line(), t.column());
        }
        if (match(Tag.LPAREN)) {
            SyntaxTree.Expression inner = parseExpression();
            expect(Tag.RPAREN, Diagnostics.Code.SYNTAX_ERROR, "')' attendu");
            return inner;
        }
        // PR 0 (niveau 2) : aiguillages vers les collections (Membre 3)
        if (check(Tag.HASH)) return parseCollectionLiteral();
        if (check(Tag.NEW)) return parseNew();
        if (check(Tag.OCCURRENCE)) return parseOccurrence(); // Membre 2, niveau 4
        if (match(Tag.THIS)) {
            if (!match(Tag.DOT)) {
                throw error(Diagnostics.Code.UNSUPPORTED_FEATURE, "this s'utilise seulement avec this.nom");
            }
            Token name = expect(Tag.ID, Diagnostics.Code.SYNTAX_ERROR, "nom attendu après 'this.'");
            if (check(Tag.LPAREN)) return parseCall(name); // this.f(1) : pareil que f(1)
            return new SyntaxTree.FieldRef(name.lexeme(), name.line(), name.column());
        }
        throw error(Diagnostics.Code.SYNTAX_ERROR, "expression attendue");
    }

    /** Le nom est lu ; le token courant est '('. */
    private SyntaxTree.Expression parseCall(Token name) {
        advance(); // (
        List<SyntaxTree.Expression> arguments = parseArguments();
        expect(Tag.RPAREN, Diagnostics.Code.SYNTAX_ERROR, "')' attendu pour fermer l'appel");
        return new SyntaxTree.Call(name.lexeme(), arguments, name.line(), name.column());
    }

    /** Lit « expr {, expr} » jusqu'à ')' (non consommée) ; liste vide si ')' arrive tout de suite. */
    private List<SyntaxTree.Expression> parseArguments() {
        List<SyntaxTree.Expression> arguments = new ArrayList<>();
        if (check(Tag.RPAREN)) return arguments;
        do {
            arguments.add(parseExpression());
        } while (match(Tag.COMMA));
        return arguments;
    }

    /**
     * Instruction qui commence par un nom ou this : x = 5, this.x = 5, f(1), liste.add(1).
     * Factorisation à gauche : on lit d'abord la partie commune, puis '=' décide si c'est une affectation.
     */
    private SyntaxTree.Statement parseIdStatement() {
        SyntaxTree.Expression first = parsePostfix();
        if (check(Tag.ASSIGN)) {
            return parseAssignRest(first); // Membre 1
        }
        if (check(Tag.PLUS) || check(Tag.MINUS) || check(Tag.STAR) || check(Tag.SLASH)) {
            Token op = peek();
            Token next = tokens.get(pos + 1); // existe toujours : le dernier token est EOF
            if (next.tag() == Tag.ASSIGN || next.tag() == op.tag()) { // x += 1, x++, x--
                throw unsupportedOperator(op.lexeme() + next.lexeme());
            }
        }
        if (!(first instanceof SyntaxTree.Call) && !(first instanceof SyntaxTree.MemberCall)) {
            throw error(Diagnostics.Code.SYNTAX_ERROR, "une instruction est une affectation ou un appel");
        }
        match(Tag.SEMICOLON);
        return new SyntaxTree.ExprStatement(first, first.line(), first.column());
    }

    /** Le token courant commence-t-il une instruction par un mot réservé ? (une valeur ne peut pas commencer ainsi) */
    private boolean startsKeywordStatement() {
        return check(Tag.INFO) || check(Tag.SPAWN) || check(Tag.KILLME) || check(Tag.VAR) || check(Tag.VAL)
                || check(Tag.IF) || check(Tag.WHILE) || check(Tag.RETURN)
                || check(Tag.EMIT) || check(Tag.SETSKILL);
    }

    /** return valeur   ou   return  (suivi de '}' ou ';'). */
    private SyntaxTree.Statement parseReturn() {
        Token keyword = advance(); // return
        SyntaxTree.Expression value = null;
        if (!check(Tag.SEMICOLON) && !check(Tag.RBRACE) && !startsKeywordStatement()) {
            value = parseExpression(); // « return x » : x est toujours la valeur (docs/TABLE_LL1.md, §10)
        }
        match(Tag.SEMICOLON);
        return new SyntaxTree.ReturnStatement(value, keyword.line(), keyword.column());
    }

    // =====================================================================================
    //  MEMBRE 3 : if / else / while, collections List et Set, new
    //  <if>    → if ( <expr> ) <bloc> [ else ( <if> | <bloc> ) ]
    //  <while> → while ( <expr> ) <bloc>
    //  <collection> → # [ <expr> { , <expr> } ]  |  # { <expr> { , <expr> } }  |  # { <expr> -> ... (map, Membre 4)
    //  <new>   → new <type> ( <args> )
    // =====================================================================================

    // IA : écrit avec l'aide de Claude, relu et expliqué par Ali (Membre 3)
    private SyntaxTree.Statement parseIf() {
        Token keyword = advance(); // if
        expect(Tag.LPAREN, Diagnostics.Code.SYNTAX_ERROR, "'(' attendu après 'if'");
        SyntaxTree.Expression condition = parseExpression();
        expect(Tag.RPAREN, Diagnostics.Code.SYNTAX_ERROR, "')' attendu après la condition");
        List<SyntaxTree.Statement> thenBody = parseBlock(); // accolades obligatoires : sinon MISSING_BRACE
        List<SyntaxTree.Statement> elseBody = new ArrayList<>();
        if (match(Tag.ELSE)) {
            if (check(Tag.IF)) {
                elseBody.add(parseIf()); // « else if » : un if à l'intérieur du else
            } else {
                elseBody = parseBlock();
            }
        }
        return new SyntaxTree.IfStatement(condition, thenBody, elseBody, keyword.line(), keyword.column());
    }

    // IA : écrit avec l'aide de Claude, relu et expliqué par Ali (Membre 3)
    private SyntaxTree.Statement parseWhile() {
        Token keyword = advance(); // while
        expect(Tag.LPAREN, Diagnostics.Code.SYNTAX_ERROR, "'(' attendu après 'while'");
        SyntaxTree.Expression condition = parseExpression();
        expect(Tag.RPAREN, Diagnostics.Code.SYNTAX_ERROR, "')' attendu après la condition");
        List<SyntaxTree.Statement> body = parseBlock();
        return new SyntaxTree.WhileStatement(condition, body, keyword.line(), keyword.column());
    }

    /** Le token courant est '#'. #[...] : liste ; #{...} : ensemble, ou map si une flèche suit le 1er élément. */
    // IA : écrit avec l'aide de Claude, relu et expliqué par Ali (Membre 3)
    private SyntaxTree.Expression parseCollectionLiteral() {
        Token hash = advance(); // #
        if (match(Tag.LBRACKET)) {
            if (check(Tag.RBRACKET)) {
                SyntaxError err = error(Diagnostics.Code.UNSUPPORTED_FEATURE,
                        "#[] vide : type non déductible, écrire new ArrayList<T>()");
                advance(); // consomme ']' : la reprise après l'erreur repart au bon endroit
                throw err;
            }
            List<SyntaxTree.Expression> elements = new ArrayList<>();
            elements.add(parseExpression());
            parseElementsUntil(elements, Tag.RBRACKET);
            return new SyntaxTree.ListLiteral(elements, hash.line(), hash.column());
        }
        if (match(Tag.LBRACE)) {
            if (check(Tag.RBRACE)) {
                SyntaxError err = error(Diagnostics.Code.UNSUPPORTED_FEATURE,
                        "#{} vide est ambigu : écrire new HashSet<T>() ou new HashMap<K,V>()");
                advance(); // consomme '}' : sinon le mode panique le prendrait pour la fin du bloc
                throw err;
            }
            SyntaxTree.Expression first = parseExpression();
            if (check(Tag.ARROW)) {
                return parseMapRest(hash, first); // c'est une map : le Membre 4 continue
            }
            List<SyntaxTree.Expression> elements = new ArrayList<>();
            elements.add(first);
            parseElementsUntil(elements, Tag.RBRACE);
            return new SyntaxTree.SetLiteral(elements, hash.line(), hash.column());
        }
        throw error(Diagnostics.Code.SYNTAX_ERROR, "'[' ou '{' attendu après '#'");
    }

    /** Petit helper : lit « , expr » tant qu'il y a des virgules, puis consomme la fermeture. */
    private void parseElementsUntil(List<SyntaxTree.Expression> elements, Tag closing) {
        while (match(Tag.COMMA)) {
            elements.add(parseExpression());
        }
        expect(closing, Diagnostics.Code.SYNTAX_ERROR,
                "'" + (closing == Tag.RBRACKET ? "]" : "}") + "' attendu pour fermer la collection");
    }

    /** new ArrayList<Integer>()  (pour TOUTES les collections : le Membre 4 vérifie et traduit les maps). */
    // IA : écrit avec l'aide de Claude, relu et expliqué par Ali (Membre 3)
    private SyntaxTree.Expression parseNew() {
        Token keyword = advance(); // new
        SyntaxTree.TypeRef type = parseType();
        expect(Tag.LPAREN, Diagnostics.Code.SYNTAX_ERROR, "'(' attendu après le type");
        List<SyntaxTree.Expression> arguments = parseArguments();
        expect(Tag.RPAREN, Diagnostics.Code.SYNTAX_ERROR, "')' attendu");
        return new SyntaxTree.NewObject(type, arguments, keyword.line(), keyword.column());
    }

    // =====================================================================================
    //  MEMBRE 4 : maps et imports (squelettes de la PR 0)
    // =====================================================================================

    /** Le '#', '{' et la première clé sont lus ; le token courant est '->'. */
    // IA : implémentation avec l'aide de ChatGPT (Membre 4).
    private SyntaxTree.Expression parseMapRest(Token hash, SyntaxTree.Expression firstKey) {
        List<SyntaxTree.MapEntry> entries = new ArrayList<>();
        SyntaxTree.Expression key = firstKey;
        do {
            expect(Tag.ARROW, Diagnostics.Code.SYNTAX_ERROR, "'->' attendu après la clé");
            SyntaxTree.Expression value = parseExpression();
            entries.add(new SyntaxTree.MapEntry(key, value, key.line(), key.column()));
            if (!match(Tag.COMMA)) break;
            key = parseExpression();
        } while (true);
        expect(Tag.RBRACE, Diagnostics.Code.MISSING_BRACE, "'}' attendu à la fin de la map");
        return new SyntaxTree.MapLiteral(entries, hash.line(), hash.column());
    }

    /** Le token courant est IMPORT. */
    private SyntaxTree.ImportDecl parseImport() {

        // Consume the import keyword
        Token keyword = expect(
                Tag.IMPORT,
                Diagnostics.Code.SYNTAX_ERROR,
                "'import' expected"
        );

        // Read the first identifier
        Token first = expect(
                Tag.ID,
                Diagnostics.Code.SYNTAX_ERROR,
                "Identifier expected after import"
        );

        StringBuilder name = new StringBuilder(first.lexeme());

        // Read the remaining parts of the qualified name
        while (match(Tag.DOT)) {

            // Support wildcard imports
            if (match(Tag.STAR)) {
                name.append(".*");
                break;
            }

            Token part = expect(
                    Tag.ID,
                    Diagnostics.Code.SYNTAX_ERROR,
                    "Identifier expected after '.'"
            );

            name.append(".").append(part.lexeme());
        }

        // Optional semicolon
        match(Tag.SEMICOLON);

        return new SyntaxTree.ImportDecl(
                name.toString(),
                keyword.line(),
                keyword.column()
        );
    }


    // =====================================================================================
    //  NIVEAU 4 : squelette. Chaque membre remplit ses méthodes (contrat du niveau 4, §5)
    // =====================================================================================

    /** Le token courant est EVENT. event Ping { val value : int } */
    private SyntaxTree.EventDecl parseEvent() {
        throw notImplemented("Membre 1", "event");
    }

    /** Le token courant est EMIT. emit(new Ping(1)) */
    private SyntaxTree.Statement parseEmit() {
        throw notImplemented("Membre 2", "emit");
    }

    /** Le token courant est OCCURRENCE. occurrence.value */
    private SyntaxTree.Expression parseOccurrence() {
        throw notImplemented("Membre 2", "occurrence");
    }

    /** « on » est consommé ; le token courant est le nom de l'événement. on Ping [garde] { ... } */
    private SyntaxTree.Node parseEventHandler(Token on) {
        Token name = advance(); // le nom de l'événement
        SyntaxTree.Expression guard = null;
        if (match(Tag.LBRACKET)) {
            guard = parseExpression();
            expect(Tag.RBRACKET, Diagnostics.Code.SYNTAX_ERROR, "']' attendu après la garde");
        }
        List<SyntaxTree.Statement> body = parseBlock();
        return new SyntaxTree.EventHandler(name.lexeme(), guard, body, on.line(), on.column());
    }

    /** Le token courant est CAPACITY. capacity Calc { def add(a : int, b : int) : int } */
    private SyntaxTree.CapacityDecl parseCapacity() {
        throw notImplemented("Membre 4", "capacity");
    }

    /** Le token courant est SKILL. skill BasicCalc implements Calc { ... } */
    private SyntaxTree.SkillDecl parseSkill() {
        throw notImplemented("Membre 4", "skill");
    }

    /** Le token courant est SETSKILL. setSkill(new BasicCalc()) */
    private SyntaxTree.Statement parseSetSkill() {
        throw notImplemented("Membre 4", "setSkill");
    }

    // =====================================================================================
    //  OUTILS COMMUNS (lecture des tokens, erreurs, mode panique)
    // =====================================================================================

    private Token peek() {
        return tokens.get(pos);
    }

    private Token advance() {
        Token t = tokens.get(pos);
        if (t.tag() != Tag.EOF) pos++;
        return t;
    }

    private boolean check(Tag tag) {
        return peek().tag() == tag;
    }

    private boolean match(Tag tag) {
        if (check(tag)) {
            advance();
            return true;
        }
        return false;
    }

    /** Consomme un token du type voulu, sinon signale l'erreur et sort de la méthode. */
    private Token expect(Tag tag, Diagnostics.Code code, String message) {
        if (check(tag)) return advance();
        throw error(code, message);
    }

    /** Signale une erreur à la position du token courant. Utilisation : throw error(...). */
    private SyntaxError error(Diagnostics.Code code, String message) {
        Token t = peek();
        diag.report(code, t.line(), t.column(), message + " (trouvé " + describe(t) + ")");
        return new SyntaxError();
    }

    private SyntaxError notImplemented(String who, String what) {
        return error(Diagnostics.Code.UNSUPPORTED_FEATURE, "pas encore implémenté : " + what + " [TODO " + who + "]");
    }

    /**
     * MODE PANIQUE : jette les tokens jusqu'à un token de l'ensemble de
     * synchronisation. Les blocs { ... } sont sautés d'un seul coup pour ne pas s'arrêter
     * sur une accolade fermante interne.
     */
    private void synchronize(Tag... syncSet) {
        while (!check(Tag.EOF)) {
            for (Tag tag : syncSet) {
                if (check(tag)) return;
            }
            if (check(Tag.LBRACE)) skipBlock();
            else advance();
        }
    }

    private void skipBlock() {
        advance(); // {
        int depth = 1;
        while (depth > 0 && !check(Tag.EOF)) {
            Token t = advance();
            if (t.tag() == Tag.LBRACE) depth++;
            else if (t.tag() == Tag.RBRACE) depth--;
        }
    }

    private static String describe(Token t) {
        return t.tag() == Tag.EOF ? "fin de fichier" : "'" + t.lexeme() + "'";
    }
}

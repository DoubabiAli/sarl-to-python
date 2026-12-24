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
        while (!check(Tag.EOF)) {
            if (check(Tag.AGENT)) {
                try {
                    agents.add(parseAgent());
                } catch (SyntaxError e) {
                    synchronize(Tag.AGENT); // FIRST(agent) ∪ FOLLOW(agent) = { agent, EOF }
                }
            } else {
                Token t = advance();
                diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, t.line(), t.column(),
                        "seules les déclarations 'agent' sont supportées au niveau du fichier (trouvé "
                                + describe(t) + ")");
                synchronize(Tag.AGENT);
            }
        }
        return new SyntaxTree.ProgramNode(agents, first.line(), first.column());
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
                synchronize(Tag.ON, Tag.USES, Tag.VAR, Tag.VAL,
                        Tag.DEF, Tag.RBRACE); // FIRST(member) + FOLLOW(members)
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
    //  <member>  → uses id <ids> | on <handler>        (factorisation à gauche du « on »)
    //  <handler> → Initialize <block> | Destroy <guard> <block>
    // =====================================================================================
    // NIVEAU 2 - PR 0c : Membre 1
    private SyntaxTree.Node parseMethod() {
        throw notImplemented("Membre 1", "parseMethod");
    }
    private SyntaxTree.Node parseMember() {

        // Niveau 2 - Membre 1
        if (check(Tag.VAR) || check(Tag.VAL)) {
            return parseVarDecl();
        }

        if (check(Tag.DEF)) {
            return parseMethod();
        }

        // Niveau 1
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
            throw error(Diagnostics.Code.UNSUPPORTED_FEATURE,
                    "seuls les handlers 'on Initialize' et 'on Destroy' sont supportés");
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
                synchronize(Tag.INFO, Tag.SPAWN, Tag.KILLME,
                        Tag.VAR, Tag.VAL, Tag.IF, Tag.WHILE,
                        Tag.RETURN, Tag.ID, Tag.THIS,
                        Tag.RBRACE); // FIRST(statement) + FOLLOW(statements)
            }
        }


        if (!match(Tag.RBRACE)) {
            diag.report(Diagnostics.Code.MISSING_BRACE, open.line(), open.column(),
                    "l'accolade '{' de ce bloc n'est jamais fermée");
            throw new SyntaxError();
        }
        return body;
    }
    // =====================================================================================
// NIVEAU 2 - PR 0c : squelettes des instructions
// =====================================================================================

// MEMBRE 1 : declarations et affectations

    private SyntaxTree.Statement parseVarDecl() {
        throw notImplemented("Membre 1", "parseVarDecl");
    }

    private SyntaxTree.Statement parseAssignRest(SyntaxTree.Expression cible) {
        throw notImplemented("Membre 1", "parseAssignRest");
    }

// MEMBRE 2 : return et instructions commencant par ID ou THIS

    private SyntaxTree.Statement parseReturn() {
        throw notImplemented("Membre 2", "parseReturn");
    }

    private SyntaxTree.Statement parseIdStatement() {
        throw notImplemented("Membre 2", "parseIdStatement");
    }

// MEMBRE 3 : controle de flux

    private SyntaxTree.Statement parseIf() {
        throw notImplemented("Membre 3", "parseIf");
    }

    private SyntaxTree.Statement parseWhile() {
        throw notImplemented("Membre 3", "parseWhile");
    }

    private SyntaxTree.Statement parseStatement() {

        // Niveau 1
        if (check(Tag.INFO)) return parseInfo();
        if (check(Tag.SPAWN)) return parseSpawn();
        if (check(Tag.KILLME)) return parseKillMe();

        // Niveau 2 - Membre 1
        if (check(Tag.VAR) || check(Tag.VAL)) return parseVarDecl();

        // Niveau 2 - Membre 2
        if (check(Tag.RETURN)) return parseReturn();
        if (check(Tag.ID) || check(Tag.THIS)) return parseIdStatement();

        // Niveau 2 - Membre 3
        if (check(Tag.IF)) return parseIf();
        if (check(Tag.WHILE)) return parseWhile();

        throw error(Diagnostics.Code.UNSUPPORTED_FEATURE,
                "instruction non supportée");
    }

    private SyntaxTree.Statement parseInfo() {
        Token keyword = advance(); // info
        expect(Tag.LPAREN, Diagnostics.Code.SYNTAX_ERROR, "'(' attendu après 'info'");
        SyntaxTree.Expression message = parseExpression();
        expect(Tag.RPAREN, Diagnostics.Code.SYNTAX_ERROR, "')' attendu");
        match(Tag.SEMICOLON); // le ';' est facultatif en SARL
        return new SyntaxTree.InfoStatement(message, keyword.line(), keyword.column());
    }


    // NIVEAU 2 - PR 0c : expressions (Membre 2)

    private SyntaxTree.Expression parseExpression() {
        return parsePrimary();
    }

    // MEMBRE 2 : expressions unaires et appels

    private SyntaxTree.Expression parseUnary() {
        throw notImplemented("Membre 2", "parseUnary");
    }

    private SyntaxTree.Expression parsePostfix() {
        throw notImplemented("Membre 2", "parsePostfix");
    }

    private List<SyntaxTree.Expression> parseArguments() {
        throw notImplemented("Membre 2", "parseArguments");
    }

    // MEMBRE 3 : collections et creation d'objets

    private SyntaxTree.Expression parseCollectionLiteral() {
        throw notImplemented("Membre 3", "parseCollectionLiteral");
    }

    private SyntaxTree.Expression parseNew() {
        throw notImplemented("Membre 3", "parseNew");
    }

    // MEMBRE 4 : dictionnaires

    private SyntaxTree.Expression parseMapRest(
            Token hash, SyntaxTree.Expression premiereCle) {
        throw notImplemented("Membre 4", "parseMapRest");
    }



    private SyntaxTree.Expression parsePrimary() {
        Token t = peek();

        // Niveau 1
        if (match(Tag.STRING)) {
            return new SyntaxTree.StringLiteral(t.lexeme(), t.line(), t.column());
        }

        if (match(Tag.NUMBER)) {
            return new SyntaxTree.NumberLiteral(t.lexeme(), t.line(), t.column());
        }

        if (match(Tag.ID)) {
            return new SyntaxTree.VariableRef(t.lexeme(), t.line(), t.column());
        }

        if (check(Tag.TRUE) || check(Tag.FALSE)) {
            return parseBooleanExpression();
        }

        // Niveau 2 - Membre 3
        if (check(Tag.HASH)) {
            return parseCollectionLiteral();
        }

        if (check(Tag.NEW)) {
            return parseNew();
        }

        throw error(Diagnostics.Code.SYNTAX_ERROR, "expression attendue");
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

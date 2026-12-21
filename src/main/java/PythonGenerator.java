import java.util.List;

/**
 * Générateur de code : parcourt l'arbre syntaxique et écrit le Python.
 * Les parseurs n'écrivent JAMAIS de Python ; ce fichier ne lit JAMAIS de tokens.
 *
 * Écrire le Python UNIQUEMENT avec line(...) : l'indentation est gérée par indent/dedent.
 * Les méthodes marquées « MEMBRE n » sont à écrire par ce membre.
 */
public final class PythonGenerator {

    private final Diagnostics diag;
    private final StringBuilder out = new StringBuilder();
    private int indent = 0;

    public PythonGenerator(Diagnostics diag) {
        this.diag = diag;
    }

    public String generate(SyntaxTree.ProgramNode program) {
        line("# Genere par le transpileur SARL -> Python. Ne pas modifier a la main.");
        line("from sarl_runtime import Agent");
        line("");
        line("");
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
        if (expression instanceof SyntaxTree.VariableRef) return ((SyntaxTree.VariableRef) expression).name();
        diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, expression.line(), expression.column(),
                "pas de génération Python pour " + expression.getClass().getSimpleName());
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

/**
 * Analyse sémantique.
 * La syntaxe est correcte ; on vérifie maintenant le SENS : noms déclarés, doublons...
 * On le fait en 2 passes pour qu'un agent puisse en créer un autre déclaré plus bas dans le fichier.
 */
public final class Semantic {

    private final Diagnostics diag;

    public Semantic(Diagnostics diag) {
        this.diag = diag;
    }

    public void analyze(SyntaxTree.ProgramNode program) {
        SymbolTable global = new SymbolTable(null);

        // Passe 1 (MEMBRE 1) : déclarer tous les agents
        for (SyntaxTree.AgentNode agent : program.agents()) {
            if (global.get(agent.name()) != null) {
                diag.report(Diagnostics.Code.DUPLICATE_DECLARATION, agent.line(), agent.column(),
                        "l'agent " + agent.name() + " est déclaré plusieurs fois");
            } else {
                global.declare(agent.name(),
                        new SymbolTable.Symbol(agent.name(), "agent", agent.line(), agent.column()));
            }
        }

        // Passe 2 : vérifier le contenu de chaque agent
        for (SyntaxTree.AgentNode agent : program.agents()) {
            checkAgent(agent, global);
        }
    }

    private void checkAgent(SyntaxTree.AgentNode agent, SymbolTable global) {
        checkInitialize(agent);       // MEMBRE 3 : au plus UN on Initialize par agent
        checkDestroy(agent);          // MEMBRE 4 : au plus UN on Destroy par agent

        // MEMBRE 2 : dans chaque corps de handler, spawn(typeof(X)) doit viser un agent déclaré
        // IA : vérification des spawn dans les handlers
        for (SyntaxTree.Node member : agent.members()) {

            if (member instanceof SyntaxTree.InitializeNode) {
                SyntaxTree.InitializeNode init = (SyntaxTree.InitializeNode) member; // Java 11 : cast
                for (SyntaxTree.Statement statement : init.body()) {
                    checkSpawn(statement, global);
                }
            }

            if (member instanceof SyntaxTree.DestroyNode) {
                SyntaxTree.DestroyNode destroy = (SyntaxTree.DestroyNode) member;
                for (SyntaxTree.Statement statement : destroy.body()) {
                    checkSpawn(statement, global);
                }
            }
        }
    }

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

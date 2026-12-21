import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Tests du MEMBRE 2 (uses Lifecycle et spawn). Modèle : AgentTest.
 * Ces tests vérifient le TEXTE Python généré. Le comportement exécuté (UUID différents,
 * UUID du parent conservé) est testé en Python : runtime/test_sarl_spawn.py.
 * Java 11 : les blocs de texte """...""" n'existent pas, les sources SARL sont écrites avec "\n".
 */
class SpawnTest {

    @Test
    void spawningAKnownAgentProducesAnInstance() {

        // IA : aide à la création du test de transpilation spawn

        // Programme SARL à traduire
        String source =
                "agent Parent {\n"
                + "    uses Lifecycle\n"
                + "\n"
                + "    on Initialize {\n"
                + "        spawn(typeof(ChildAgent))\n"
                + "    }\n"
                + "}\n"
                + "\n"
                + "agent ChildAgent {\n"
                + "}\n";

        // Lancer le transpileur
        Transpiler.Result result = Transpiler.transpile(source);

        // Vérifier que la traduction réussit
        assertTrue(result.success(),
                "La traduction SARL vers Python doit réussir : "
                        + result.errors());

        // Vérifier que la classe ChildAgent est générée
        assertTrue(result.python().contains("class ChildAgent(Agent):"));

        // Vérifier que l'instruction spawn est générée
        assertTrue(result.python().contains(
                "self.runtime.spawn(ChildAgent, spawner=self)"
        ));
    }

    @Test
    void initializationArgumentsRemainInOrder() {

        // IA : aide à la création du test d'ordre des arguments

        String source =
                "agent Parent {\n"
                + "    uses Lifecycle\n"
                + "\n"
                + "    on Initialize {\n"
                + "        spawn(typeof(ChildAgent), \"Ali\", 20)\n"
                + "    }\n"
                + "}\n"
                + "\n"
                + "agent ChildAgent {\n"
                + "}\n";

        Transpiler.Result result = Transpiler.transpile(source);

        assertTrue(result.success(),
                "La traduction doit réussir : " + result.errors());

        assertTrue(result.python().contains(
                "self.runtime.spawn(ChildAgent, \"Ali\", 20, spawner=self)"
        ));
    }

    @Test
    void unknownAgentTypesAndUnsupportedSpawnFormsProduceErrors() {

        // IA : vérification d'un type d'agent inexistant

        String source =
                "agent Parent {\n"
                + "    uses Lifecycle\n"
                + "\n"
                + "    on Initialize {\n"
                + "        spawn(typeof(AgentInconnu))\n"
                + "    }\n"
                + "}\n";

        Transpiler.Result result = Transpiler.transpile(source);

        assertFalse(result.success(),
                "La traduction doit échouer si l'agent n'existe pas");

        assertTrue(result.has(Diagnostics.Code.UNKNOWN_AGENT_TYPE),
                "L'erreur UNKNOWN_AGENT_TYPE est attendue");

        String invalidSource =
                "agent Parent {\n"
                + "    uses Lifecycle\n"
                + "\n"
                + "    on Initialize {\n"
                + "        spawn(ChildAgent)\n"
                + "    }\n"
                + "}\n"
                + "\n"
                + "agent ChildAgent {}\n";

        Transpiler.Result invalidResult =
                Transpiler.transpile(invalidSource);

        assertFalse(invalidResult.success());

        assertTrue(
                invalidResult.has(Diagnostics.Code.MALFORMED_SPAWN),
                "Une forme spawn sans typeof doit être rejetée"
        );
    }

    // ----- tests ajoutés lors de la fin du niveau 1 (IA : écrits avec l'aide de Claude)

    @Test
    void booleanArgumentsAreTranslated() {
        Transpiler.Result r = Transpiler.transpile(
                "agent P { on Initialize { spawn(typeof(C), \"Max\", 20, true) } }\nagent C {}");
        assertTrue(r.success());
        assertTrue(r.python().contains("self.runtime.spawn(C, \"Max\", 20, True, spawner=self)"));
    }

    @Test
    void spawnInDestroyHandlerIsChecked() {
        Transpiler.Result r = Transpiler.transpile("agent P { on Destroy { spawn(typeof(Ghost)) } }");
        assertFalse(r.success());
        assertTrue(r.has(Diagnostics.Code.UNKNOWN_AGENT_TYPE));
    }

    @Test
    void agentDeclaredLaterCanBeSpawned() {
        // deux passes dans le Semantic : C est connu même s'il est écrit après P
        Transpiler.Result r = Transpiler.transpile(
                "agent P { on Initialize { spawn(typeof(C)) } }\nagent C { on Initialize { info(\"c\") } }");
        assertTrue(r.success());
    }

    @Test
    void unclosedSpawnIsMalformed() {
        Transpiler.Result r = Transpiler.transpile("agent P { on Initialize { spawn(typeof(C) } }\nagent C {}");
        assertFalse(r.success());
        assertTrue(r.has(Diagnostics.Code.MALFORMED_SPAWN));
    }

    @Test
    void usesLifecycleProducesNoPythonCode() {
        Transpiler.Result r = Transpiler.transpile("agent A { uses Lifecycle, Logging }");
        assertTrue(r.success());
        assertTrue(r.python().contains("class A(Agent):\n    pass"));
    }

    @Test
    void unknownCapacityIsReported() {
        Transpiler.Result r = Transpiler.transpile("agent A { uses Behaviors }");
        assertFalse(r.success());
        assertTrue(r.has(Diagnostics.Code.UNSUPPORTED_FEATURE));
    }
}

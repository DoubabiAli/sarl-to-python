import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;
/** Tests du MEMBRE 2 (spawn) : PLUS TARD, pas dans le périmètre de la première semaine. Modèle : AgentTest. */
class SpawnTest {

    @Test
    void spawningAKnownAgentProducesAnInstance() {

        // IA : aide à la création du test de transpilation spawn

        // Programme SARL à traduire
        String source = """
        agent Parent {
            uses Lifecycle

            on Initialize {
                spawn(typeof(ChildAgent))
            }
        }

        agent ChildAgent {
        }
        """;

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

    @Disabled("Plus tard (Membre 2)")
    @Test
    void twoSpawnedAgentsHaveDifferentUuids() {
    }


    @Test
    void initializationArgumentsRemainInOrder() {

        // IA : aide à la création du test d'ordre des arguments

        String source = """
        agent Parent {
            uses Lifecycle

            on Initialize {
                spawn(typeof(ChildAgent), "Ali", 20)
            }
        }

        agent ChildAgent {
        }
        """;

        Transpiler.Result result = Transpiler.transpile(source);

        assertTrue(result.success(),
                "La traduction doit réussir : " + result.errors());

        assertTrue(result.python().contains(
                "self.runtime.spawn(ChildAgent, \"Ali\", 20, spawner=self)"
        ));
    }

    @Disabled("Plus tard (Membre 2)")
    @Test
    void spawnerUuidIsPreserved() {
    }


    @Test
    void unknownAgentTypesAndUnsupportedSpawnFormsProduceErrors() {

        // IA : vérification d'un type d'agent inexistant

        String source = """
        agent Parent {
            uses Lifecycle

            on Initialize {
                spawn(typeof(AgentInconnu))
            }
        }
        """;

        Transpiler.Result result = Transpiler.transpile(source);

        assertFalse(result.success(),
                "La traduction doit échouer si l'agent n'existe pas");

        assertTrue(result.has(Diagnostics.Code.UNKNOWN_AGENT_TYPE),
                "L'erreur UNKNOWN_AGENT_TYPE est attendue");
        String invalidSource = """
    agent Parent {
        uses Lifecycle

        on Initialize {
            spawn(ChildAgent)
        }
    }

    agent ChildAgent {}
    """;

        Transpiler.Result invalidResult =
                Transpiler.transpile(invalidSource);

        assertFalse(invalidResult.success());

        assertTrue(
                invalidResult.has(Diagnostics.Code.MALFORMED_SPAWN),
                "Une forme spawn sans typeof doit être rejetée"
        );
    }

}

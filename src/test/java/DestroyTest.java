import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
/**
 * Tests du MEMBRE 4 : on Destroy (avec garde facultative [true] / [false]) et killMe.
 * Le comportement exécuté de l'arrêt (états, Destroy une seule fois) est testé en Python :
 * runtime/test_sarl_destroy.py. Modèle : AgentTest.
 */
class DestroyTest {

    // TEST 1: Basic on Destroy
    @Test
    void destroyHandlerBecomesAMethod() {
        Transpiler.Result r = Transpiler.transpile(
                "agent A { on Destroy { info(\"bye\") } }"
        );

        assertTrue(r.success());
        assertTrue(r.python().contains(
                "def on_destroy(self, occurrence):"
        ));
        assertTrue(r.python().contains(
                "self.info(\"bye\")"
        ));
    }

    // TEST 2: Empty body
    @Test
    void emptyHandlerBodyBecomesPass() {
        Transpiler.Result r = Transpiler.transpile(
                "agent A { on Destroy { } }"
        );

        assertTrue(r.success());
        assertTrue(r.python().contains(
                "def on_destroy(self, occurrence):\n        pass"
        ));
    }

    // TEST 3: Agent without Destroy
    @Test
    void agentWithoutHandlerStillWorks() {
        Transpiler.Result r = Transpiler.transpile(
                "agent A {}"
        );

        assertTrue(r.success());
        assertTrue(r.python().contains(
                "class A(Agent):\n    pass"
        ));
    }

    // TEST 4: Guard [true]
    @Test
    void trueGuardGeneratesPythonCondition() {
        Transpiler.Result r = Transpiler.transpile(
                "agent A { on Destroy [true] { info(\"bye\") } }"
        );

        assertTrue(r.success());
        assertTrue(r.python().contains("if True:"));
    }

    // TEST 5: Guard [false]
    @Test
    void falseGuardGeneratesPythonCondition() {
        Transpiler.Result r = Transpiler.transpile(
                "agent A { on Destroy [false] { info(\"bye\") } }"
        );

        assertTrue(r.success());
        assertTrue(r.python().contains("if False:"));
    }

    // TEST 6: Empty guard is invalid
    @Test
    void emptyGuardGetsADiagnostic() {
        Transpiler.Result r = Transpiler.transpile(
                "agent A { on Destroy [] { } }"
        );

        assertFalse(r.success());
        assertTrue(r.has(Diagnostics.Code.SYNTAX_ERROR));
    }

    // TEST 6b: Guard that is not true/false is not supported
    @Test
    void nonBooleanGuardIsUnsupported() {
        Transpiler.Result r = Transpiler.transpile(
                "agent A { on Destroy [x] { } }"
        );

        assertFalse(r.success());
        assertTrue(r.has(Diagnostics.Code.UNSUPPORTED_FEATURE));
    }

    // TEST 6c: Missing { after on Destroy
    @Test
    void missingBraceAfterDestroyIsReported() {
        Transpiler.Result r = Transpiler.transpile(
                "agent A { on Destroy info(\"x\") }"
        );

        assertFalse(r.success());
        assertTrue(r.has(Diagnostics.Code.MISSING_BRACE));
    }

    // TEST 7: Duplicate Destroy handlers
    @Test
    void twoDestroyHandlersGetADiagnostic() {
        Transpiler.Result r = Transpiler.transpile(
                "agent A { on Destroy {} on Destroy {} }"
        );

        assertFalse(r.success());
        assertTrue(r.has(
                Diagnostics.Code.DUPLICATE_HANDLER
        ));
    }

    // TEST 8: killMe translation
    // This tests code generation only, not runtime execution.
    @Test
    void killMeGeneratesStopCall() {
        Transpiler.Result r = Transpiler.transpile(
                "agent A { on Destroy { killMe } }"
        );

        assertTrue(r.success());
        assertTrue(r.python().contains(
                "self.runtime.stop(self)"
        ));
    }

    // TEST 9: Handler order
    @Test
    void initializeAndDestroyKeepTheirOrder() {
        Transpiler.Result r = Transpiler.transpile(
                "agent A { on Initialize {} on Destroy {} }"
        );

        assertTrue(r.success());

        assertTrue(
                r.python().indexOf("on_initialize")
                        < r.python().indexOf("on_destroy")
        );
    }
}


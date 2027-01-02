import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Tests du MEMBRE 3 (niveau 4) : on Ping [garde] { ... }. */
class EventHandlerTest {

    private static final String PING = "event Ping { val value : int } ";
    private static final String WAIT = "attend la déclaration event (branche membre1-event) : enlever @Disabled après la fusion";

    private static Transpiler.Result agent(String members) {
        return Transpiler.transpile(PING + "agent A { " + members + " }");
    }

    // ----- tests qui marchent sans la partie du Membre 1

    @Test
    void unknownEventIsRejected() {
        Transpiler.Result r = Transpiler.transpile("agent A { on Zut { } }");
        assertFalse(r.success());
        assertTrue(r.has(Diagnostics.Code.UNKNOWN_SYMBOL));
    }

    @Test
    void emptyGuardIsASyntaxError() {
        assertTrue(Transpiler.transpile("agent A { on Ping [] { } }").has(Diagnostics.Code.SYNTAX_ERROR));
    }

    @Test
    void guardMustBeClosed() {
        assertTrue(Transpiler.transpile("agent A { on Ping [true { } }").has(Diagnostics.Code.SYNTAX_ERROR));
    }

    @Test
    void handlerNeedsABlock() {
        assertTrue(Transpiler.transpile("agent A { on Ping }").has(Diagnostics.Code.MISSING_BRACE));
    }

    @Test
    void initializeAndDestroyAreUnchanged() {
        Transpiler.Result r = Transpiler.transpile("agent A { on Initialize { } on Destroy [true] { } }");
        assertTrue(r.success());
        assertTrue(r.python().contains("def on_initialize") && r.python().contains("def on_destroy"));
    }

    // ----- tests qui ont besoin de la déclaration event (Membre 1)

    @Disabled(WAIT)
    @Test
    void handlerWithoutGuardBecomesAMethod() {
        Transpiler.Result r = agent("on Ping { info(\"a\") }");
        assertTrue(r.success());
        assertTrue(r.python().contains("def on_Ping(self, occurrence):\n        self.info(\"a\")"));
    }

    @Disabled(WAIT)
    @Test
    void emptyHandlerBecomesPass() {
        Transpiler.Result r = agent("on Ping { }");
        assertTrue(r.success());
        assertTrue(r.python().contains("def on_Ping(self, occurrence):\n        pass"));
    }

    @Disabled(WAIT)
    @Test
    void guardBecomesAnIf() {
        Transpiler.Result r = agent("on Ping [1 < 2] { info(\"a\") }");
        assertTrue(r.success());
        assertTrue(r.python().contains("def on_Ping(self, occurrence):\n        if 1 < 2:\n            self.info(\"a\")"));
    }

    @Disabled(WAIT)
    @Test
    void guardWithEmptyBody() {
        Transpiler.Result r = agent("on Ping [true] { }");
        assertTrue(r.success());
        assertTrue(r.python().contains("        if True:\n            pass"));
    }

    @Disabled(WAIT)
    @Test
    void twoHandlersForTheSameEventAreRejected() {
        Transpiler.Result r = agent("on Ping { } on Ping [true] { }");
        assertFalse(r.success());
        assertTrue(r.has(Diagnostics.Code.DUPLICATE_HANDLER));
    }

    @Disabled(WAIT)
    @Test
    void methodWithTheHandlerNameIsRejected() {
        Transpiler.Result r = agent("on Ping { } def on_Ping() { }");
        assertFalse(r.success());
        assertTrue(r.has(Diagnostics.Code.DUPLICATE_DECLARATION));
    }

    @Disabled(WAIT)
    @Test
    void guardMustBeABoolean() {
        Transpiler.Result r = agent("on Ping [1] { }");
        assertFalse(r.success());
        assertTrue(r.has(Diagnostics.Code.TYPE_MISMATCH));
    }

    @Disabled(WAIT)
    @Test
    void bodyIsChecked() {
        Transpiler.Result r = agent("on Ping { info(zzz) }");
        assertFalse(r.success());
        assertTrue(r.has(Diagnostics.Code.UNKNOWN_SYMBOL));
    }

    @Disabled(WAIT)
    @Test
    void eventMayBeDeclaredBelow() {
        Transpiler.Result r = Transpiler.transpile("agent A { on Ping { } } " + PING);
        assertTrue(r.success());
        assertTrue(r.python().contains("def on_Ping"));
    }

    @Disabled(WAIT)
    @Test
    void twoAgentsMayHandleTheSameEvent() {
        Transpiler.Result r = Transpiler.transpile(PING + "agent A { on Ping { } } agent B { on Ping { } }");
        assertTrue(r.success());
        assertTrue(r.python().contains("class B(Agent):\n    def on_Ping"));
    }
}

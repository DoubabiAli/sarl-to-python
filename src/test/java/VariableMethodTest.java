import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests des champs, variables et méthodes def (partie du MEMBRE 1, version PROVISOIRE).
 * Cas tirés de l'étape 6 de docs/membres/NIVEAU2_MEMBRE_1.md : la version du Membre 1 doit aussi les passer.
 * IA : écrits avec l'aide de Claude.
 */
class VariableMethodTest {

    private static Transpiler.Result agent(String members) {
        return Transpiler.transpile("agent A { " + members + " }");
    }

    private static void assertPython(Transpiler.Result r, String expected) {
        assertTrue(r.success(), "la transpilation devrait réussir : " + r.errors());
        assertTrue(r.python().contains(expected), "Python attendu :\n" + expected + "\nobtenu :\n" + r.python());
    }

    private static void assertError(Transpiler.Result r, Diagnostics.Code code) {
        assertFalse(r.success(), "la transpilation devrait échouer");
        assertTrue(r.has(code), code + " attendu, obtenu : " + r.errors());
    }

    @Test
    void fieldsGoInTheConstructor() {
        assertPython(agent("var x : int = 1 val y = \"a\" var z : double"),
                "class A(Agent):\n    def __init__(self, runtime=None):\n        super().__init__(runtime)\n"
                        + "        self.x = 1\n        self.y = \"a\"\n        self.z = 0.0\n");
    }

    @Test
    void agentWithoutFieldHasNoConstructor() {
        assertFalse(agent("def f() { }").python().contains("__init__"));
    }

    @Test
    void localVariableHidesField() {
        assertPython(agent("var x : int = 1 def f() { x = 3 var x = 2 x = 4 }"),
                "        self.x = 3\n        x = 2\n        x = 4\n");
    }

    @Test
    void methodWithParameters() {
        assertPython(agent("def f(a : int, b : int) : int { return a }"),
                "    def f(self, a, b):\n        return a\n");
    }

    @Test
    void duplicatesAreRejected() {
        assertError(agent("def f() { var a = 1 var a = 2 }"), Diagnostics.Code.DUPLICATE_DECLARATION);
        assertError(agent("def f() { var a = 1 if (true) { var a = 2 } }"), Diagnostics.Code.DUPLICATE_DECLARATION);
        assertError(agent("def f(a : int) { var a = 2 }"), Diagnostics.Code.DUPLICATE_DECLARATION);
        assertError(agent("def f(a : int, a : int) { }"), Diagnostics.Code.DUPLICATE_DECLARATION);
        assertError(agent("var x = 1 var x = 2"), Diagnostics.Code.DUPLICATE_DECLARATION);
        assertError(agent("var x = 1 def x() { }"), Diagnostics.Code.DUPLICATE_DECLARATION);
    }

    @Test
    void valAndParametersCannotBeReassigned() {
        assertError(agent("def f() { val a = 1 a = 2 }"), Diagnostics.Code.IMMUTABLE_ASSIGNMENT);
        assertError(agent("val a = 1 def f() { this.a = 2 }"), Diagnostics.Code.IMMUTABLE_ASSIGNMENT);
        assertError(agent("def f(a : int) { a = 2 }"), Diagnostics.Code.IMMUTABLE_ASSIGNMENT);
    }

    @Test
    void parameterIsVisibleOnlyInItsMethod() {
        assertError(agent("def f(a : int) { } def g() { info(a) }"), Diagnostics.Code.UNKNOWN_SYMBOL);
    }

    @Test
    void typesAreInferredAndChecked() {
        assertError(agent("def f() { var a = 1 a = \"x\" }"), Diagnostics.Code.TYPE_MISMATCH);
        assertTrue(agent("def f() { var n : int = 1 var b : Integer = n }").success());
        assertError(agent("var x : Foo"), Diagnostics.Code.UNSUPPORTED_FEATURE);
    }

    @Test
    void reservedNamesAreRenamed() {
        assertPython(agent("var from : int = 1"), "        self.from_ = 1\n");
        // state et id existent déjà dans la classe Agent du runtime : les écraser casserait l'agent
        assertPython(agent("var state = 1 on Initialize { state = 2 }"), "        self.state_ = 2\n");
    }

    @Test
    void everyPathMustReturn() {
        assertError(agent("def f() : int { }"), Diagnostics.Code.UNSUPPORTED_FEATURE);
        assertError(agent("def f(b : boolean) : int { if (b) { return 1 } }"), Diagnostics.Code.UNSUPPORTED_FEATURE);
        assertTrue(agent("def f(b : boolean) : int { if (b) { return 1 } else { return 2 } }").success());
    }

    @Test
    void fieldCannotUseALaterField() {
        assertError(agent("var a = b var b = 1"), Diagnostics.Code.UNKNOWN_SYMBOL);
    }
}

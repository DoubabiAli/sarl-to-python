import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests du MEMBRE 2 au niveau 2 : expressions, appels, return.
 * Les cas du tableau de l'étape 7 de docs/membres/NIVEAU2_MEMBRE_2.md, puis quelques cas en plus.
 * IA : écrits avec l'aide de Claude, à relire par le Membre 2.
 */
class ExpressionTest {

    /** Code SARL placé dans on Initialize. */
    private static Transpiler.Result run(String body) {
        return agent("on Initialize { " + body + " }");
    }

    /** Membres SARL placés directement dans l'agent. */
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

    // ----- priorités et parenthèses

    @Test
    void multiplicationBeforeAddition() {
        assertPython(run("var a = 1 + 2 * 3"), "a = 1 + 2 * 3\n");
        assertPython(run("var b = (1 + 2) * 3"), "b = (1 + 2) * 3\n");
    }

    @Test
    void rightSubtractionKeepsParentheses() {
        assertPython(run("var a = 5 - (3 - 1)"), "a = 5 - (3 - 1)\n");
        assertPython(run("var a = 5 - 3 - 1"), "a = 5 - 3 - 1\n"); // associativité à gauche
    }

    @Test
    void logicalOperators() {
        assertPython(run("var a = true && !false || false"), "a = True and not False or False\n");
    }

    @Test
    void comparisons() {
        assertPython(run("var a = 1 < 2"), "a = 1 < 2\n");
        assertPython(run("var a = (1 < 2) == true"), "a = (1 < 2) == True\n");
    }

    @Test
    void divisions() {
        assertPython(run("var a = 7 / 2"), "a = int(7 / 2)\n");
        assertPython(run("var a = 7.0 / 2"), "a = 7.0 / 2\n");
    }

    @Test
    void incompatibleTypes() {
        assertError(run("var a = 1 + \"x\""), Diagnostics.Code.TYPE_MISMATCH);
        assertError(run("var a = 1 && true"), Diagnostics.Code.TYPE_MISMATCH);
    }

    // ----- appels de méthodes de l'agent

    @Test
    void callIsTranslatedWithSelf() {
        assertPython(agent("def f(a : int) { } on Initialize { f(1) }"), "        self.f(1)\n");
        assertPython(agent("def f(a : int) { } on Initialize { this.f(1) }"), "        self.f(1)\n");
    }

    @Test
    void callUsedAsValueHasTheReturnType() {
        assertPython(agent("def f(a : int) : int { return a } on Initialize { var x : int = f(1) + f(2) }"),
                "        x = self.f(1) + self.f(2)\n");
        assertPython(agent("def f(a : int) : int { return a } on Initialize { var x = f(7) / f(2) }"),
                "        x = int(self.f(7) / self.f(2))\n");
    }

    @Test
    void methodDeclaredLaterCanBeCalled() {
        assertPython(agent("def f() { g() } def g() { }"), "        self.g()\n");
    }

    @Test
    void wrongCallsAreRejected() {
        assertError(agent("def f(a : int) { } on Initialize { f(1, 2) }"), Diagnostics.Code.WRONG_ARGUMENT_COUNT);
        assertError(agent("def f(a : int) { } on Initialize { f(\"x\") }"), Diagnostics.Code.TYPE_MISMATCH);
        assertError(run("inconnue(1)"), Diagnostics.Code.UNKNOWN_SYMBOL);
    }

    @Test
    void methodWithoutReturnTypeHasNoValue() {
        assertError(agent("def f() { } on Initialize { var x = f() }"), Diagnostics.Code.UNSUPPORTED_FEATURE);
    }

    // ----- return

    @Test
    void returnValue() {
        assertPython(agent("def f() : int { return 1 }"), "    def f(self):\n        return 1\n");
        assertPython(agent("def f() : double { return 1 }"), "        return 1\n"); // int accepté comme double
    }

    @Test
    void returnWithoutValue() {
        assertPython(agent("def f() { return }"), "        return\n");
        assertPython(run("if (true) { return; } info(\"a\")"), "            return\n");
    }

    @Test
    void wrongReturnsAreRejected() {
        assertError(agent("def f() : int { return \"x\" }"), Diagnostics.Code.TYPE_MISMATCH);
        assertError(agent("def f() : int { return }"), Diagnostics.Code.TYPE_MISMATCH);
        assertError(agent("def f() { return 1 }"), Diagnostics.Code.TYPE_MISMATCH);
        assertError(run("return 1"), Diagnostics.Code.TYPE_MISMATCH);
    }

    // ----- instructions qui commencent par un nom

    @Test
    void assignmentAndCallAreDistinguished() {
        Transpiler.Result r = agent("var x : int def y(a : int) { } on Initialize { x = 1 this.x = 2 y(1) }");
        assertPython(r, "        self.x = 1\n        self.x = 2\n        self.y(1)\n");
    }

    @Test
    void expressionAloneIsNotAStatement() {
        assertError(run("var x = 1 x"), Diagnostics.Code.SYNTAX_ERROR);
    }

    /** Contrat §2 : du SARL valide mais hors du sous-ensemble donne UNSUPPORTED_FEATURE, pas SYNTAX_ERROR. */
    @Test
    void validSarlOutsideTheSubsetIsUnsupported() {
        String[] bodies = {
            "var x = 1 x += 1", "var x = 1 x++", "var x = 1 x--", "var b = 1 === 1", "var b = 1 !== 1",
            "var x = 2 ** 3", "for (i : 0..3) { info(\"a\") }", "switch (1) { }", "var x = null",
            "val a = if (true) { 1 } else { 2 }"
        };
        for (String body : bodies) {
            assertError(run(body), Diagnostics.Code.UNSUPPORTED_FEATURE);
            assertFalse(run(body).has(Diagnostics.Code.SYNTAX_ERROR), body + " : " + run(body).errors());
        }
        assertError(agent("def f<T>(a : T) { }"), Diagnostics.Code.UNSUPPORTED_FEATURE);
        assertError(run("var f = [x|x]"), Diagnostics.Code.UNSUPPORTED_FEATURE);
    }

    @Test
    void thisFieldMustExist() {
        assertError(run("var x = 1 this.x = 2"), Diagnostics.Code.UNKNOWN_SYMBOL); // x est local
    }

    @Test
    void infoRefusesCollections() {
        assertError(run("var l = #[1] info(l)"), Diagnostics.Code.UNSUPPORTED_FEATURE);
    }

    // ----- l'exemple commun du contrat (§9), comparé en entier

    @Test
    void contractExample() throws IOException {
        Transpiler.Result r = Transpiler.transpile(Files.readString(Path.of("examples/Counter.sarl")));
        assertPython(r,
                "from sarl_runtime import Agent\n"
                + "\n"
                + "\n"
                + "class Counter(Agent):\n"
                + "    def __init__(self, runtime=None):\n"
                + "        super().__init__(runtime)\n"
                + "        self.count = 0\n"
                + "        self.names = []\n"
                + "\n"
                + "    def increment(self, step):\n"
                + "        n = self.count + step\n"
                + "        self.count = n\n"
                + "        return n\n"
                + "\n"
                + "    def on_initialize(self, occurrence):\n"
                + "        self.info(\"start\")\n"
                + "        i = 0\n"
                + "        while i < 3:\n"
                + "            if i == 1:\n"
                + "                self.info(\"one\")\n"
                + "            else:\n"
                + "                self.info(\"other\")\n"
                + "            i = i + 1\n"
                + "        self.names.append(\"a\")\n");
    }
}

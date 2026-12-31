import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests du MEMBRE 3 au niveau 2 : if / else / while, List et Set.
 * Le tableau de l'étape 7 de docs/membres/NIVEAU2_MEMBRE_3.md, dans l'ordre, puis quelques cas en plus.
 * IA : écrits avec l'aide de Claude, relus et expliqués par Ali.
 */
class ControlCollectionTest {

    /** Met le code SARL dans « agent A { on Initialize { ... } } » et le transpile. */
    private static Transpiler.Result run(String body) {
        return Transpiler.transpile("agent A { on Initialize { " + body + " } }");
    }

    /** Le Python attendu, à l'intérieur de on_initialize (8 espaces d'indentation). */
    private static void assertPython(Transpiler.Result r, String expected) {
        assertTrue(r.success(), "la transpilation devrait réussir : " + r.errors());
        assertTrue(r.python().contains(expected), "Python attendu :\n" + expected + "\nobtenu :\n" + r.python());
    }

    private static void assertError(Transpiler.Result r, Diagnostics.Code code) {
        assertFalse(r.success(), "la transpilation devrait échouer");
        assertTrue(r.has(code), code + " attendu, obtenu : " + r.errors());
    }

    // ----- if / else / while

    @Test
    void simpleIf() {
        assertPython(run("if (true) { info(\"a\") }"),
                "        if True:\n            self.info(\"a\")\n");
    }

    @Test
    void ifElse() {
        assertPython(run("if (true) { info(\"a\") } else { info(\"b\") }"),
                "        if True:\n            self.info(\"a\")\n        else:\n            self.info(\"b\")\n");
    }

    @Test
    void elseIfBecomesElif() {
        Transpiler.Result r = run("if (true) { info(\"a\") } else if (false) { info(\"b\") } else { info(\"c\") }");
        assertPython(r, "        if True:\n            self.info(\"a\")\n        elif False:\n            self.info(\"b\")\n"
                + "        else:\n            self.info(\"c\")\n");
        // un else vide ne fait rien : il n'est pas écrit (le Python reste valide)
        assertPython(run("if (true) { } else if (false) { } else { }"), "        elif False:\n            pass\n");
    }

    @Test
    void nestedIfHasTwoIndentationLevels() {
        assertPython(run("if (true) { if (false) { info(\"a\") } }"),
                "        if True:\n            if False:\n                self.info(\"a\")\n");
    }

    @Test
    void whileLoop() {
        assertPython(run("while (true) { info(\"a\") }"),
                "        while True:\n            self.info(\"a\")\n");
    }

    @Test
    void emptyBodyBecomesPass() {
        assertPython(run("while (true) { }"), "        while True:\n            pass\n");
    }

    @Test
    void nonBooleanConditionIsRejected() {
        assertError(run("if (1) { }"), Diagnostics.Code.TYPE_MISMATCH);
    }

    @Test
    void ifWithoutBracesIsRejected() {
        assertError(run("if (true) info(\"a\")"), Diagnostics.Code.MISSING_BRACE);
    }

    // ----- List et Set

    @Test
    void newArrayListBecomesEmptyList() {
        assertPython(run("var l = new ArrayList<Integer>()"), "        l = []\n");
    }

    @Test
    void listLiteral() {
        assertPython(run("var l = #[1, 2]"), "        l = [1, 2]\n");
    }

    @Test
    void emptySetIsSetNotDict() {
        Transpiler.Result r = run("var s = new HashSet<Integer>()");
        assertPython(r, "        s = set()\n");
        assertFalse(r.python().contains("s = {}"), "{} est un dictionnaire en Python, pas un ensemble");
    }

    @Test
    void setLiteral() {
        assertPython(run("var s = #{1, 2}"), "        s = {1, 2}\n");
    }

    @Test
    void addOnListIsAppendAndAddOnSetStaysAdd() {
        Transpiler.Result r = run("var l = new ArrayList<Integer>() l.add(1) var s = new HashSet<Integer>() s.add(1)");
        assertPython(r, "        l.append(1)\n");
        assertPython(r, "        s.add(1)\n");
    }

    @Test
    void listOnlyOperationOnSetIsRejected() {
        assertError(run("var s = #{1} var x = s.get(0)"), Diagnostics.Code.UNSUPPORTED_FEATURE);
    }

    @Test
    void wrongElementTypeIsRejected() {
        assertError(run("var l = new ArrayList<Integer>() l.add(\"x\")"), Diagnostics.Code.TYPE_MISMATCH);
    }

    @Test
    void addUsedAsValueIsRejected() {
        assertError(run("var l = new ArrayList<Integer>() var b = l.add(1)"), Diagnostics.Code.UNSUPPORTED_FEATURE);
    }

    @Test
    void addOnLiteralIsRejected() {
        assertError(run("var l = #[1] l.add(2)"), Diagnostics.Code.UNSUPPORTED_FEATURE);
    }

    @Test
    void boxedTypesAreAccepted() {
        assertPython(run("var l = new ArrayList<Integer>() var n : int = 1 l.add(n)"), "        l.append(n)\n");
    }

    @Test
    void emptyLiteralIsRejected() {
        assertError(run("var l = #[]"), Diagnostics.Code.UNSUPPORTED_FEATURE);
    }

    // ----- cas en plus

    @Test
    void valueOperationsOnCollections() {
        Transpiler.Result r = run("var l = #[1, 2] var n = l.size() var g = l.get(0) var c = l.contains(2)");
        assertPython(r, "        n = len(l)\n        g = l[0]\n        c = (2 in l)\n");
    }

    @Test
    void wrongArgumentCountIsRejected() {
        assertError(run("var l = new ArrayList<Integer>() l.add(1, 2)"), Diagnostics.Code.WRONG_ARGUMENT_COUNT);
    }

    @Test
    void emptySetLiteralIsRejected() {
        assertError(run("var s = #{}"), Diagnostics.Code.UNSUPPORTED_FEATURE);
    }

    @Test
    void variableDeclaredInIfDoesNotExistAfterIt() {
        // le corps d'un if a sa propre portée (checkBlock)
        assertError(run("if (true) { var z = 1 } info(z)"), Diagnostics.Code.UNKNOWN_SYMBOL);
    }

    @Test
    void literalCannotBeStoredInDeclaredList() {
        // un littéral est immuable : on ne le met pas dans une List déclarée (contrat §5)
        assertError(run("var l : List<Integer> = #[1]"), Diagnostics.Code.TYPE_MISMATCH);
    }

    @Test
    void exampleOfTheTaskSheet() {
        Transpiler.Result r = run("var liste = new ArrayList<Integer>() var i = 0 "
                + "while (i < 3) { if (i == 1) { liste.add(i) } else { info(\"autre\") } i = i + 1 } "
                + "var s = #{1, 2}");
        assertPython(r, "        liste = []\n"
                + "        i = 0\n"
                + "        while i < 3:\n"
                + "            if i == 1:\n"
                + "                liste.append(i)\n"
                + "            else:\n"
                + "                self.info(\"autre\")\n"
                + "            i = i + 1\n"
                + "        s = {1, 2}\n");
    }
}

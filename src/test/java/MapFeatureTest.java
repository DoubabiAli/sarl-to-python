import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Tests des maps du membre 4. IA : écrits avec l'aide de ChatGPT. */
class MapFeatureTest {
    private static Transpiler.Result run(String body) {
        return Transpiler.transpile("agent A { on Initialize { " + body + " } }");
    }

    private static void python(String body, String... fragments) {
        Transpiler.Result result = run(body);
        assertTrue(result.success(), () -> result.errors().toString());
        for (String fragment : fragments) {
            assertTrue(result.python().contains(fragment), () -> result.python());
        }
    }

    private static void rejected(String body, Diagnostics.Code code) {
        Transpiler.Result result = run(body);
        assertFalse(result.success());
        assertTrue(result.has(code), () -> result.errors().toString());
    }

    @Test void hashMap() {
        python("var m = new HashMap<String, Integer>() m.put(\"Bob\", 23) m.put(\"Bob\", 24) var x = m.get(\"Bob\") var n = m.size() var b = m.containsKey(\"Alice\")",
                "m = {}", "m[\"Bob\"] = 23", "m[\"Bob\"] = 24", "x = m.get(\"Bob\")", "n = len(m)", "b = (\"Alice\" in m)");
    }

    @Test void literal() {
        python("var m = #{\"a\" -> 1, \"b\" -> 2} var x = m.get(\"a\")",
                "m = {\"a\": 1, \"b\": 2}", "m.get(\"a\")");
    }

    @Test void treeMap() {
        python("var m = new TreeMap<String, Integer>() m.put(\"b\", 1)", "m = {}", "m[\"b\"] = 1");
    }

    @Test void wrongValue() {
        rejected("var m = new HashMap<String, Integer>() m.put(\"a\", \"x\")", Diagnostics.Code.TYPE_MISMATCH);
    }

    @Test void wrongKey() {
        rejected("var m = new HashMap<String, Integer>() m.put(1, 1)", Diagnostics.Code.TYPE_MISMATCH);
    }

    @Test void putAsValue() {
        rejected("var m = new HashMap<String, Integer>() var x = m.put(\"a\", 1)", Diagnostics.Code.UNSUPPORTED_FEATURE);
    }

    @Test void immutable() {
        rejected("var m = #{\"a\" -> 1} m.put(\"b\", 2)", Diagnostics.Code.UNSUPPORTED_FEATURE);
    }

    @Test void sortedOperation() {
        rejected("var m = new TreeMap<String, Integer>() var k = m.firstKey()", Diagnostics.Code.UNSUPPORTED_FEATURE);
    }

    @Test void unsupportedOperation() {
        rejected("var m = new HashMap<String, Integer>() m.remove(\"a\")", Diagnostics.Code.UNSUPPORTED_FEATURE);
    }

    @Test void collectionKey() {
        rejected("var m = new HashMap<List<Integer>, Integer>()", Diagnostics.Code.UNSUPPORTED_FEATURE);
    }

    @Test void wrongArity() {
        rejected("var m = new HashMap<String, Integer>() m.put(\"a\")", Diagnostics.Code.WRONG_ARGUMENT_COUNT);
    }

    @Test void incompatibleLiteral() {
        rejected("var m = #{\"a\" -> 1, \"b\" -> \"x\"}", Diagnostics.Code.TYPE_MISMATCH);
    }

    @Test void constructorArgument() {
        rejected("var m = new HashMap<String, Integer>(2)", Diagnostics.Code.UNSUPPORTED_FEATURE);
    }
}

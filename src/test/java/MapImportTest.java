import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

// MEMBER 4 - LEVELS 2 AND 3
// IA : implemented with the help of ChatGPT.

class MapImportTest {

    @Test
    void supportedImports() {

        String source = "import java.util.Map\n"
                + "import java.util.HashMap\n"
                + "import java.util.TreeMap\n"
                + "import java.util.List\n"
                + "import java.util.ArrayList\n"
                + "import java.util.Set\n"
                + "import java.util.HashSet\n"
                + "\n"
                + "agent A {}\n";

        var result = Transpiler.transpile(source);

        assertTrue(result.success());
    }

    @Test
    void wildcardImport() {

        String source = "import java.util.*\n"
                + "\n"
                + "agent A {}\n";

        var result = Transpiler.transpile(source);

        assertTrue(result.success());
    }

    @Test
    void unsupportedImport() {

        String source = "import java.io.File\n"
                + "\n"
                + "agent A {}\n";

        var result = Transpiler.transpile(source);

        assertFalse(result.success());

        assertTrue(result.has(
                Diagnostics.Code.UNSUPPORTED_FEATURE
        ));
    }

    @Test
    void malformedImport() {

        String source = "import java.util.\n"
                + "\n"
                + "agent A {}\n";

        var result = Transpiler.transpile(source);

        assertFalse(result.success());

        assertTrue(result.has(
                Diagnostics.Code.SYNTAX_ERROR
        ));
    }

    @Test
    void importWithSemicolon() {

        String source = "import java.util.HashMap;\n"
                + "\n"
                + "agent A {}\n";

        var result = Transpiler.transpile(source);

        assertTrue(result.success());
    }

    @Test
    void nativeImportsNotGenerated() {

        String source = "import java.util.HashMap\n"
                + "import java.util.TreeMap\n"
                + "\n"
                + "agent A {}\n";

        var result = Transpiler.transpile(source);

        assertTrue(result.success());

        assertFalse(result.python().contains("java.util"));

        assertTrue(result.python().contains(
                "from sarl_runtime import Agent"
        ));
    }

    @Test
    void translationRegistryWorks() {

        assertEquals("dict",
                TranslationRegistry.getPythonType(
                        "java.util.HashMap"));

        assertEquals("list",
                TranslationRegistry.getPythonType(
                        "java.util.ArrayList"));

        assertEquals("set",
                TranslationRegistry.getPythonType(
                        "java.util.HashSet"));

        assertFalse(
                TranslationRegistry.isSupported(
                        "java.io.File"));
    }
}
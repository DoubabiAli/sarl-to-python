import java.io.InputStream;
import java.io.IOException;
import java.util.Properties;

// MEMBER 4 - LEVELS 2 AND 3

public final class TranslationRegistry {

    private static final Properties translations =
            loadTranslations();

    private TranslationRegistry() {
    }

    private static Properties loadTranslations() {

        Properties properties = new Properties();

        try (InputStream input = TranslationRegistry.class
                .getResourceAsStream("/libraryTranslation.properties")) {

            if (input == null) {
                throw new IllegalStateException(
                        "Translation table not found"
                );
            }

            properties.load(input);

        } catch (IOException e) {
            throw new IllegalStateException(
                    "Unable to load translation table", e
            );
        }

        return properties;
    }

    public static boolean isSupported(String library) {
        return translations.containsKey(library);
    }

    public static String getPythonType(String library) {
        return translations.getProperty(library);
    }
}

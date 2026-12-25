import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Collecte toutes les erreurs de la transpilation. Une seule instance, partagée par toutes les étapes. */
public final class Diagnostics {

    /** Codes d'erreur communs (codes partagés par le groupe). On n'en invente pas d'autres sans prévenir le groupe. */
    public enum Code {
        SYNTAX_ERROR, UNEXPECTED_CHARACTER, MISSING_IDENTIFIER, MISSING_BRACE,
        UNSUPPORTED_FEATURE, DUPLICATE_DECLARATION, DUPLICATE_HANDLER, INVALID_HANDLER,
        MALFORMED_SPAWN, UNKNOWN_AGENT_TYPE,
        // niveau 2 (contrat, §7) : PROVISOIRE, à aligner avec la PR 0a du Membre 1
        UNKNOWN_SYMBOL, TYPE_MISMATCH, IMMUTABLE_ASSIGNMENT, WRONG_ARGUMENT_COUNT
    }

    /** Une erreur : code + position + message. (Java 11 : classe à la place d'un record.) */
    public static final class Entry {
        private final Code code;
        private final int line;
        private final int column;
        private final String message;

        public Entry(Code code, int line, int column, String message) {
            this.code = code;
            this.line = line;
            this.column = column;
            this.message = message;
        }

        public Code code() {
            return code;
        }

        public int line() {
            return line;
        }

        public int column() {
            return column;
        }

        public String message() {
            return message;
        }

        public String format() {
            return "ERREUR [" + code + "] ligne " + line + ", colonne " + column + " : " + message;
        }

        @Override
        public String toString() {
            return format();
        }
    }

    private final List<Entry> entries = new ArrayList<>();

    public void report(Code code, int line, int column, String message) {
        entries.add(new Entry(code, line, column, message));
    }

    public boolean hasErrors() {
        return !entries.isEmpty();
    }

    public boolean has(Code code) {
        for (Entry e : entries) {
            if (e.code() == code) return true;
        }
        return false;
    }

    public List<Entry> all() {
        return Collections.unmodifiableList(entries);
    }
}

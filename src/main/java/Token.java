/**
 * Un token = un nom (tag) + un attribut (lexeme).
 * Pour un STRING, le lexeme est le contenu SANS les guillemets (échappements déjà traités).
 * line et column commencent à 1 et servent aux messages d'erreur.
 * (Java 11 : une classe à champs final à la place d'un record.)
 */
public final class Token {
    private final Tag tag;
    private final String lexeme;
    private final int line;
    private final int column;

    public Token(Tag tag, String lexeme, int line, int column) {
        this.tag = tag;
        this.lexeme = lexeme;
        this.line = line;
        this.column = column;
    }

    public Tag tag() {
        return tag;
    }

    public String lexeme() {
        return lexeme;
    }

    public int line() {
        return line;
    }

    public int column() {
        return column;
    }

    @Override
    public String toString() {
        return "<" + tag + "," + lexeme + "> " + line + ":" + column;
    }
}

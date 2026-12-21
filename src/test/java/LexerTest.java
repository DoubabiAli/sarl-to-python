import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LexerTest {

    private static List<Token> lex(String source, Diagnostics diag) {
        return new Lexer(source, diag).tokenize();
    }

    private static List<Tag> tags(String source) {
        return lex(source, new Diagnostics()).stream().map(Token::tag).collect(Collectors.toList());
    }

    @Test
    void agentDeclaration() {
        assertEquals(List.of(Tag.AGENT, Tag.ID, Tag.LBRACE, Tag.RBRACE, Tag.EOF), tags("agent A {}"));
    }

    @Test
    void keywordsComeFromTheKeywordTable() {
        assertEquals(List.of(Tag.ON, Tag.INITIALIZE, Tag.DESTROY, Tag.SPAWN, Tag.TYPEOF, Tag.KILLME, Tag.INFO,
                Tag.USES, Tag.ID, Tag.EOF), tags("on Initialize Destroy spawn typeof killMe info uses Foo"));
    }

    @Test
    void positionsStartAtOne() {
        List<Token> tokens = lex("agent A {\n  on", new Diagnostics());
        Token on = tokens.get(3);
        assertEquals(Tag.ON, on.tag());
        assertEquals(2, on.line());
        assertEquals(3, on.column());
    }

    @Test
    void stringAttributeHasNoQuotesAndEscapesAreResolved() {
        Token t = lex("\"a\\nb\" 'x'", new Diagnostics()).get(0);
        assertEquals(Tag.STRING, t.tag());
        assertEquals("a\nb", t.lexeme());
    }

    @Test
    void numbers() {
        List<Token> tokens = lex("20 3.14", new Diagnostics());
        assertEquals("20", tokens.get(0).lexeme());
        assertEquals("3.14", tokens.get(1).lexeme());
    }

    @Test
    void commentsAreSkipped() {
        assertEquals(List.of(Tag.AGENT, Tag.EOF), tags("// ligne\n/* bloc\n sur 2 lignes */ agent"));
    }

    @Test
    void unexpectedCharacterIsReportedAndScanningContinues() {
        Diagnostics diag = new Diagnostics();
        List<Token> tokens = lex("agent @ A", diag);
        assertTrue(diag.has(Diagnostics.Code.UNEXPECTED_CHARACTER));
        assertEquals(List.of(Tag.AGENT, Tag.ID, Tag.EOF), tokens.stream().map(Token::tag).collect(Collectors.toList()));
    }

    @Test
    void unterminatedString() {
        Diagnostics diag = new Diagnostics();
        lex("\"abc", diag);
        assertTrue(diag.has(Diagnostics.Code.SYNTAX_ERROR));
    }

    @Test
    void level23Keywords() {
        assertEquals(
                List.of(
                        Tag.VAR, Tag.VAL, Tag.DEF,
                        Tag.IF, Tag.ELSE, Tag.WHILE,
                        Tag.RETURN, Tag.NEW, Tag.IMPORT,
                        Tag.THIS, Tag.TRUE, Tag.FALSE,
                        Tag.EOF
                ),
                tags("var val def if else while return new import this true false")
        );
    }

    @Test
    void singleCharacterSymbols() {
        assertEquals(
                List.of(
                        Tag.COLON, Tag.DOT, Tag.HASH,
                        Tag.PLUS, Tag.MINUS, Tag.STAR,
                        Tag.SLASH, Tag.ASSIGN,
                        Tag.LT, Tag.GT, Tag.NOT,
                        Tag.EOF
                ),
                tags(": . # + - * / = < > !")
        );
    }

    @Test
    void doubleCharacterOperators() {
        assertEquals(
                List.of(
                        Tag.EQ, Tag.NEQ,
                        Tag.LE, Tag.GE,
                        Tag.AND, Tag.OR,
                        Tag.ARROW, Tag.EOF
                ),
                tags("== != <= >= && || ->")
        );
    }


    @Test
    void operatorsUseLongestMatch() {
        assertEquals(
                List.of(
                        Tag.ASSIGN, Tag.EQ,
                        Tag.NOT, Tag.NEQ,
                        Tag.LT, Tag.LE,
                        Tag.GT, Tag.GE,
                        Tag.MINUS, Tag.ARROW,
                        Tag.EOF
                ),
                tags("= == ! != < <= > >= - ->")
        );
    }

    @Test
    void hashMapDeclaration() {
        assertEquals(
                List.of(
                        Tag.VAR, Tag.ID, Tag.ASSIGN,
                        Tag.NEW, Tag.ID, Tag.LT,
                        Tag.ID, Tag.COMMA, Tag.ID,
                        Tag.GT, Tag.LPAREN, Tag.RPAREN,
                        Tag.EOF
                ),
                tags("var ages = new HashMap<String, Integer>()")
        );
    }

    @Test
    void mapLiteral() {
        assertEquals(
                List.of(
                        Tag.HASH, Tag.LBRACE,
                        Tag.STRING, Tag.ARROW, Tag.NUMBER,
                        Tag.COMMA,
                        Tag.STRING, Tag.ARROW, Tag.NUMBER,
                        Tag.RBRACE, Tag.EOF
                ),
                tags("#{\"a\" -> 1, \"b\" -> 2}")
        );
    }

    @Test
    void importDeclaration() {
        assertEquals(
                List.of(
                        Tag.IMPORT, Tag.ID, Tag.DOT,
                        Tag.ID, Tag.DOT, Tag.ID,
                        Tag.EOF
                ),
                tags("import java.util.HashMap")
        );
    }

    @Test
    void wildcardImport() {
        assertEquals(
                List.of(
                        Tag.IMPORT, Tag.ID, Tag.DOT,
                        Tag.ID, Tag.DOT, Tag.STAR,
                        Tag.EOF
                ),
                tags("import java.util.*")
        );
    }

    @Test
    void nestedGenericTypes() {
        assertEquals(
                List.of(
                        Tag.ID, Tag.LT, Tag.ID,
                        Tag.COMMA, Tag.ID, Tag.LT,
                        Tag.ID, Tag.GT, Tag.GT,
                        Tag.EOF
                ),
                tags("Map<String, List<Integer>>")
        );
    }


    @Test
    void invalidOperatorsAreReported() {
        Diagnostics diag = new Diagnostics();

        List<Token> tokens = lex("a & b | c", diag);

        assertTrue(diag.has(Diagnostics.Code.UNEXPECTED_CHARACTER));

        assertEquals(
                List.of(Tag.ID, Tag.ID, Tag.ID, Tag.EOF),
                tokens.stream().map(Token::tag).collect(Collectors.toList())
        );
    }



    @Test
    void operatorsAtEndOfFile() {
        assertEquals(
                List.of(Tag.ASSIGN, Tag.EOF),
                tags("=")
        );

        assertEquals(
                List.of(Tag.EQ, Tag.EOF),
                tags("==")
        );

        assertEquals(
                List.of(Tag.ARROW, Tag.EOF),
                tags("->")
        );
    }


    @Test
    void operatorPositions() {
        List<Token> tokens = lex("a\n  == b", new Diagnostics());

        Token operator = tokens.get(1);

        assertEquals(Tag.EQ, operator.tag());
        assertEquals("==", operator.lexeme());
        assertEquals(2, operator.line());
        assertEquals(3, operator.column());
    }

    @Test
    void commentsAndDivision() {
        assertEquals(
                List.of(
                        Tag.NUMBER, Tag.SLASH,
                        Tag.NUMBER, Tag.EOF
                ),
                tags("10 /* comment */ / 2 // comment")
        );
    }



}

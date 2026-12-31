import java.util.Map;
import java.util.TreeMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
/**
 * Table des symboles en chaîne de portées.
 * Une table par portée ; si un nom n'est pas trouvé ici, on cherche dans la portée englobante.
 * Ici : une portée globale qui contient les noms d'agents.
 */
public final class SymbolTable {
    // PR 0a - signature de méthode ajoutée en Java 11, à relire par le groupe
    /** Signature d'une méthode : types des paramètres et type de retour (Types.VOID si absent). */
    public static final class MethodSignature {
        private final List<SyntaxTree.TypeRef> paramTypes;
        private final SyntaxTree.TypeRef returnType;

        public MethodSignature(List<SyntaxTree.TypeRef> paramTypes, SyntaxTree.TypeRef returnType) {
            this.paramTypes = paramTypes == null
                    ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(paramTypes));
            this.returnType = returnType;
        }

        public List<SyntaxTree.TypeRef> paramTypes() {
            return paramTypes;
        }

        public SyntaxTree.TypeRef returnType() {
            return returnType;
        }
    }

    /** Un symbole : son nom, son genre ("agent"...) et sa position. (Java 11 : classe à la place d'un record.) */
    public static final class Symbol {
        private final String lexeme;
        private final String kind;
        private final int line;
        private final int column;
        private final SyntaxTree.TypeRef type;
        private final boolean mutable;
        private final MethodSignature signature;

        public Symbol(String lexeme, String kind, int line, int column,
                      SyntaxTree.TypeRef type, boolean mutable, MethodSignature signature) {
            this.lexeme = lexeme;
            this.kind = kind;
            this.line = line;
            this.column = column;
            this.type = type;
            this.mutable = mutable;
            this.signature = signature;
        }

        /** Symbole sans type ni signature : un agent (niveau 1). */
        public Symbol(String lexeme, String kind, int line, int column) {
            this(lexeme, kind, line, column, null, false, null);
        }

        /** Un champ, une variable locale ou un paramètre. */
        public Symbol(String lexeme, String kind, int line, int column,
                      SyntaxTree.TypeRef type, boolean mutable) {
            this(lexeme, kind, line, column, type, mutable, null);
        }

        public String lexeme() {
            return lexeme;
        }

        public String kind() {
            return kind;
        }

        public int line() {
            return line;
        }

        public int column() {
            return column;
        }

        public SyntaxTree.TypeRef type() {
            return type;
        }

        public boolean mutable() {
            return mutable;
        }

        public MethodSignature signature() {
            return signature;
        }
    }

    private final Map<String, Symbol> table = new TreeMap<>();
    private final SymbolTable enclosingEnvironment;

    public SymbolTable(SymbolTable enclosingEnvironment) {
        this.enclosingEnvironment = enclosingEnvironment;
    }

    public void declare(String identifier, Symbol symbol) {
        table.put(identifier, symbol);
    }

    /** Cherche le symbole dans cette portée puis dans les portées englobantes ; null si absent. */
    public Symbol get(String identifier) {
        for (SymbolTable e = this; e != null; e = e.enclosingEnvironment) {
            Symbol symbol = e.table.get(identifier);
            if (symbol != null) return symbol;
        }
        return null;
    }

    // PR 0a - getLocal pour détecter les doublons dans la même portée
    /** Cherche le symbole uniquement dans la portée courante ; null si absent. */
    public Symbol getLocal(String identifier) {
        return table.get(identifier);
    }

    public SymbolTable openContext() {
        return new SymbolTable(this);
    }

    public SymbolTable closeContext() {
        return enclosingEnvironment != null ? enclosingEnvironment : this;
    }
}

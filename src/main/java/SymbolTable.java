import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Table des symboles en chaîne de portées.
 * Une table par portée ; si un nom n'est pas trouvé ici, on cherche dans la portée englobante.
 * Ici : une portée globale qui contient les noms d'agents.
 */
public final class SymbolTable {

    /** La signature d'une méthode : types des paramètres (dans l'ordre) et type de retour (void s'il n'y en a pas). */
    public static final class Signature {
        private final List<SyntaxTree.TypeRef> parameterTypes;
        private final SyntaxTree.TypeRef returnType;

        public Signature(List<SyntaxTree.TypeRef> parameterTypes, SyntaxTree.TypeRef returnType) {
            this.parameterTypes = Collections.unmodifiableList(parameterTypes);
            this.returnType = returnType;
        }

        public List<SyntaxTree.TypeRef> parameterTypes() {
            return parameterTypes;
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
        // niveau 2 (contrat, §5) : PROVISOIRE, à aligner avec la PR 0a du Membre 1
        private final SyntaxTree.TypeRef type;   // null si inconnu (agent, ou erreur déjà signalée)
        private final boolean mutable;           // var : true ; val : false
        private final Signature signature;       // seulement pour une méthode, sinon null

        public Symbol(String lexeme, String kind, int line, int column) {
            this(lexeme, kind, line, column, null, false);
        }

        public Symbol(String lexeme, String kind, int line, int column,
                      SyntaxTree.TypeRef type, boolean mutable) {
            this(lexeme, kind, line, column, type, mutable, null);
        }

        public Symbol(String lexeme, String kind, int line, int column,
                      SyntaxTree.TypeRef type, boolean mutable, Signature signature) {
            this.lexeme = lexeme;
            this.kind = kind;
            this.line = line;
            this.column = column;
            this.type = type;
            this.mutable = mutable;
            this.signature = signature;
        }

        public Signature signature() {
            return signature;
        }

        public SyntaxTree.TypeRef type() {
            return type;
        }

        public boolean mutable() {
            return mutable;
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

    /** Cherche seulement dans CETTE portée (pour les doublons). Niveau 2, contrat §5. */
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

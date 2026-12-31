import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Informations déduites par Semantic et lues par PythonGenerator.
 * Utilise IdentityHashMap : comparaison par identité de nœud (==), pas par texte.
 */
public final class TypeInfo {
    private final Map<SyntaxTree.Node, SyntaxTree.TypeRef> types = new IdentityHashMap<>();
    private final Map<SyntaxTree.Node, String> kinds = new IdentityHashMap<>();

    public void setType(SyntaxTree.Node node, SyntaxTree.TypeRef type) {
        if (node != null && type != null) {
            types.put(node, type);
        }
    }

    public SyntaxTree.TypeRef typeOf(SyntaxTree.Node node) {
        return node == null ? null : types.get(node);
    }

    public void setKind(SyntaxTree.Node node, String kind) {
        if (node != null && kind != null) {
            kinds.put(node, kind);
        }
    }

    public String kindOf(SyntaxTree.Node node) {
        return node == null ? null : kinds.get(node);
    }
}

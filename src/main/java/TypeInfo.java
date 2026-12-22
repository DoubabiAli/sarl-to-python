import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Ce que le Semantic a compris, pour le Générateur (docs/membres/NIVEAU2_CONTRAT.md, §5).
 * Le Semantic NOTE le type de chaque expression et le genre de chaque nom ; le Générateur les LIT
 * (par exemple pour choisir append pour une liste et add pour un ensemble).
 * Les clés sont les nœuds eux-mêmes (par identité : deux nœuds identiques en texte restent distincts).
 *
 * PROVISOIRE : ce fichier appartient à la PR 0a du Membre 1. À aligner avec sa version.
 * IA : écrit avec l'aide de Claude.
 */
public final class TypeInfo {

    private final Map<SyntaxTree.Node, SyntaxTree.TypeRef> types = new IdentityHashMap<>();
    private final Map<SyntaxTree.Node, String> kinds = new IdentityHashMap<>();

    public void setType(SyntaxTree.Node node, SyntaxTree.TypeRef type) {
        if (type != null) types.put(node, type);
    }

    /** Le type calculé par le Semantic ; null s'il est inconnu. */
    public SyntaxTree.TypeRef typeOf(SyntaxTree.Node node) {
        return types.get(node);
    }

    /** "field", "local", "param" ou "method". */
    public void setKind(SyntaxTree.Node node, String kind) {
        kinds.put(node, kind);
    }

    public String kindOf(SyntaxTree.Node node) {
        return kinds.get(node);
    }
}

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Les règles de types du niveau 2 (docs/membres/NIVEAU2_CONTRAT.md, §5).
 * Tout le monde APPELLE ces méthodes, personne ne réécrit les règles ailleurs.
 *
 * PROVISOIRE : ce fichier appartient à la PR 0a du Membre 1. Il est écrit ici avec les noms du contrat
 * pour que le Membre 3 puisse avancer ; à aligner avec la version du Membre 1 quand sa PR arrive.
 * IA : écrit avec l'aide de Claude.
 */
public final class Types {

    private Types() {
    }

    public static final SyntaxTree.TypeRef INT = of("int");
    public static final SyntaxTree.TypeRef DOUBLE = of("double");
    public static final SyntaxTree.TypeRef BOOLEAN = of("boolean");
    public static final SyntaxTree.TypeRef STRING = of("String");
    /** Le type de add / put : il n'a pas de valeur (voir requireValue dans Semantic). */
    public static final SyntaxTree.TypeRef VOID = of("void");

    /** Fabrique un type sans position (types calculés par le Semantic). */
    public static SyntaxTree.TypeRef of(String name, SyntaxTree.TypeRef... arguments) {
        return new SyntaxTree.TypeRef(name, new ArrayList<>(Arrays.asList(arguments)), 0, 0);
    }

    /** Types boîtes : Integer -> int, Double -> double, Boolean -> boolean. */
    public static SyntaxTree.TypeRef unbox(SyntaxTree.TypeRef t) {
        switch (t.name()) {
            case "Integer": return INT;
            case "Double": return DOUBLE;
            case "Boolean": return BOOLEAN;
            default: return t;
        }
    }

    public static boolean isVoid(SyntaxTree.TypeRef t) {
        return t != null && t.name().equals("void");
    }

    public static boolean isBoolean(SyntaxTree.TypeRef t) {
        return unbox(t).name().equals("boolean");
    }

    public static boolean isInt(SyntaxTree.TypeRef t) {
        return unbox(t).name().equals("int");
    }

    public static boolean isNumeric(SyntaxTree.TypeRef t) {
        String n = unbox(t).name();
        return n.equals("int") || n.equals("double");
    }

    public static boolean isString(SyntaxTree.TypeRef t) {
        return t.name().equals("String");
    }

    /** List, ArrayList, ou un littéral #[...] (ImmutableList). */
    public static boolean isList(SyntaxTree.TypeRef t) {
        String n = t.name();
        return n.equals("List") || n.equals("ArrayList") || n.equals("ImmutableList");
    }

    /** Set, HashSet, ou un littéral #{...} (ImmutableSet). */
    public static boolean isSet(SyntaxTree.TypeRef t) {
        String n = t.name();
        return n.equals("Set") || n.equals("HashSet") || n.equals("ImmutableSet");
    }

    /** Map, HashMap, TreeMap, ou un littéral #{k -> v} (ImmutableMap). */
    public static boolean isMap(SyntaxTree.TypeRef t) {
        String n = t.name();
        return n.equals("Map") || n.equals("HashMap") || n.equals("TreeMap") || n.equals("ImmutableMap");
    }

    /** Un littéral (#[...], #{...}) : on peut le lire, pas le modifier. */
    public static boolean isImmutable(SyntaxTree.TypeRef t) {
        return t.name().startsWith("Immutable");
    }

    /** Même type, en ignorant les boîtes (int == Integer) et en comparant les génériques. */
    public static boolean same(SyntaxTree.TypeRef a, SyntaxTree.TypeRef b) {
        a = unbox(a);
        b = unbox(b);
        if (!a.name().equals(b.name()) || a.arguments().size() != b.arguments().size()) return false;
        for (int i = 0; i < a.arguments().size(); i++) {
            if (!same(a.arguments().get(i), b.arguments().get(i))) return false;
        }
        return true;
    }

    /** Peut-on mettre une valeur de type « value » là où « target » est attendu ? */
    public static boolean isAssignable(SyntaxTree.TypeRef target, SyntaxTree.TypeRef value) {
        if (same(target, value)) return true;
        // int est accepté là où double est attendu (pas l'inverse)
        if (unbox(target).name().equals("double") && unbox(value).name().equals("int")) return true;
        // ArrayList<T> comme List<T>, HashSet<T> comme Set<T>, HashMap/TreeMap<K,V> comme Map<K,V>
        // (un littéral Immutable* n'est PAS accepté : contrat §5)
        String declared = target.name();
        String actual = value.name();
        boolean alias = (declared.equals("List") && actual.equals("ArrayList"))
                || (declared.equals("Set") && actual.equals("HashSet"))
                || (declared.equals("Map") && (actual.equals("HashMap") || actual.equals("TreeMap")));
        if (!alias || target.arguments().size() != value.arguments().size()) return false;
        for (int i = 0; i < target.arguments().size(); i++) {
            if (!same(target.arguments().get(i), value.arguments().get(i))) return false;
        }
        return true;
    }

    /** Le type des éléments d'une liste ou d'un ensemble (List<T> -> T), null s'il manque. */
    public static SyntaxTree.TypeRef elementType(SyntaxTree.TypeRef collection) {
        List<SyntaxTree.TypeRef> args = collection.arguments();
        return args.isEmpty() ? null : args.get(0);
    }
}

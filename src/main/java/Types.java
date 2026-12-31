import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Règles de compatibilité des types partagées par les 4 membres (PR 0a - Membre 1).
 */
public final class Types {

    /** Type spécial représentant l'absence de valeur (ex. retour de add / put). */
    public static final SyntaxTree.TypeRef VOID =
            new SyntaxTree.TypeRef("void", Collections.emptyList(), 0, 0);

    private static final Set<String> IMMUTABLE_LITERALS =
            Set.of("ImmutableList", "ImmutableSet", "ImmutableMap");

    private Types() {
    }

    /** Normalise un nom de type boîte vers son équivalent primitif. */
    public static String unbox(String typeName) {
        if (typeName == null) return null;
        switch (typeName) {
            case "Integer":
                return "int";
            case "Double":
                return "double";
            case "Boolean":
                return "boolean";
            default:
                return typeName;
        }
    }

    /** Normalise un TypeRef boîte (Integer -> int, Double -> double, Boolean -> boolean). */
    public static SyntaxTree.TypeRef unbox(SyntaxTree.TypeRef type) {
        if (type == null) return null;
        String base = unbox(type.name());
        if (base.equals(type.name())) {
            return type;
        }
        return new SyntaxTree.TypeRef(base, type.arguments(), type.line(), type.column());
    }

    public static boolean isNumeric(SyntaxTree.TypeRef type) {
        if (type == null) return false;
        String base = unbox(type.name());
        return "int".equals(base) || "double".equals(base);
    }

    public static boolean isBoolean(SyntaxTree.TypeRef type) {
        if (type == null) return false;
        return "boolean".equals(unbox(type.name()));
    }

    public static boolean isVoid(SyntaxTree.TypeRef type) {
        return type != null && "void".equals(type.name());
    }

    public static boolean isImmutableLiteral(SyntaxTree.TypeRef type) {
        return type != null && IMMUTABLE_LITERALS.contains(type.name());
    }

    /** Compare deux types en normalisant les types boîtes et les arguments génériques. */
    public static boolean sameType(SyntaxTree.TypeRef a, SyntaxTree.TypeRef b) {
        if (a == null || b == null) return false;
        if (!unbox(a.name()).equals(unbox(b.name()))) return false;
        return sameArguments(a.arguments(), b.arguments());
    }

    private static boolean sameArguments(List<SyntaxTree.TypeRef> a, List<SyntaxTree.TypeRef> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) {
            if (!sameType(a.get(i), b.get(i))) return false;
        }
        return true;
    }

    /**
     * Vrai si une valeur de type « source » peut être affectée à une cible de type « target ».
     */
    public static boolean isAssignable(SyntaxTree.TypeRef target, SyntaxTree.TypeRef source) {
        if (target == null || source == null) return false;
        if (isVoid(target) || isVoid(source)) return false;

        if (sameType(target, source)) {
            return true;
        }

        String t = unbox(target.name());
        String s = unbox(source.name());

        // int -> double autorisé (pas l'inverse)
        if ("double".equals(t) && "int".equals(s)) {
            return true;
        }

        // Collections mutables vers leur interface (arguments génériques identiques)
        if ("List".equals(t) && "ArrayList".equals(s)) {
            return sameArguments(target.arguments(), source.arguments());
        }
        if ("Set".equals(t) && "HashSet".equals(s)) {
            return sameArguments(target.arguments(), source.arguments());
        }
        if ("Map".equals(t) && ("HashMap".equals(s) || "TreeMap".equals(s))) {
            return sameArguments(target.arguments(), source.arguments());
        }

        return false;
    }

    // =====================================================================================
    //  Raccourcis utilisés par Semantic et PythonGenerator (Membres 2, 3 et 4)
    //  IA : ajoutés avec l'aide de Claude pour relier la classe du Membre 1 au reste du projet
    // =====================================================================================

    public static final SyntaxTree.TypeRef INT = of("int");
    public static final SyntaxTree.TypeRef DOUBLE = of("double");
    public static final SyntaxTree.TypeRef BOOLEAN = of("boolean");
    public static final SyntaxTree.TypeRef STRING = of("String");

    /** Fabrique un type sans position (types calculés par le Semantic). */
    public static SyntaxTree.TypeRef of(String name, SyntaxTree.TypeRef... arguments) {
        return new SyntaxTree.TypeRef(name, Arrays.asList(arguments), 0, 0);
    }

    public static boolean isInt(SyntaxTree.TypeRef type) {
        return type != null && "int".equals(unbox(type.name()));
    }

    public static boolean isString(SyntaxTree.TypeRef type) {
        return type != null && "String".equals(type.name());
    }

    /** List, ArrayList, ou un littéral #[...] (ImmutableList). */
    public static boolean isList(SyntaxTree.TypeRef type) {
        return type != null && Arrays.asList("List", "ArrayList", "ImmutableList").contains(type.name());
    }

    /** Set, HashSet, ou un littéral #{...} (ImmutableSet). */
    public static boolean isSet(SyntaxTree.TypeRef type) {
        return type != null && Arrays.asList("Set", "HashSet", "ImmutableSet").contains(type.name());
    }

    /** Map, HashMap, TreeMap, ou un littéral #{k -> v} (ImmutableMap). */
    public static boolean isMap(SyntaxTree.TypeRef type) {
        return type != null && Arrays.asList("Map", "HashMap", "TreeMap", "ImmutableMap").contains(type.name());
    }

    /** Le type des éléments d'une liste ou d'un ensemble (List<T> -> T), null s'il manque. */
    public static SyntaxTree.TypeRef elementType(SyntaxTree.TypeRef collection) {
        return collection.arguments().isEmpty() ? null : collection.arguments().get(0);
    }
}

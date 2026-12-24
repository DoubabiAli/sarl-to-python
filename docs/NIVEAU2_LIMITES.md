# Limites des maps (Membre 4)

| SARL | Conditions | Python |
|---|---|---|
| `new HashMap<K,V>()` / `new TreeMap<K,V>()` | 2 types, aucun argument, clé non collection | `{}` |
| `#{k -> v, ...}` | types compatibles, littéral immuable | `{k: v, ...}` |
| `m.put(k,v)` | instruction uniquement, map mutable, types compatibles | `m[k] = v` |
| `m.get(k)` | clé compatible | `m.get(k)` |
| `m.size()` | aucun argument | `len(m)` |
| `m.containsKey(k)` | clé compatible | `(k in m)` |

- `put` Java renvoie l'ancienne valeur. Ce sous-ensemble refuse donc `put` dans une expression.
- Une clé absente donne `null` en SARL et `None` en Python.
- `TreeMap` trie les clés, `dict` préserve l'ordre d'insertion. Seules les quatre opérations ci-dessus sont traduites ; aucune opération dépendante de l'ordre (p. ex. `firstKey`, `lastKey`, parcours).
- Les collections comme clés sont refusées. Un littéral map ne peut pas être modifié.
- Les autres opérations ne font pas partie du sous-ensemble ; diagnostics explicites.

## Imports

La liste blanche est dans `src/main/resources/libraryTranslation.properties`
(7 classes/interfaces Java et l'import `java.util.*` accepté dans Semantic).
Le registre est chargé depuis le classpath. Les imports sont facultatifs et
ne produisent pas de ligne Python pour les collections natives. Les autres
imports sont refusés explicitement. Les lignes commentées de la table
ne sont pas des fonctionnalités prises en charge.
IA : document rédigé avec l'aide de ChatGPT.

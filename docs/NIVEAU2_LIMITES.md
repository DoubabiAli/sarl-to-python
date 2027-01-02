# Ce qui n'est pas supporté, et pourquoi

Règle du groupe : on n'ignore **jamais** en silence ce qu'on ne sait pas traduire. Chaque cas donne une erreur avec
la ligne et la colonne, et aucun fichier Python n'est écrit.

IA : paragraphes 1 à 4 rédigés avec l'aide de Claude, à relire par le groupe.

## 1. Constructions SARL hors du sous-ensemble : `UNSUPPORTED_FEATURE`

| SARL | Quoi écrire à la place |
|---|---|
| `x += 1`, `x++`, `x--` | `x = x + 1`, `x = x - 1` |
| `===`, `!==`, `**`, `%` | `==`, `!=`, une multiplication (`%` : pas d'équivalent) |
| `for`, `switch`, `do`, `try`, `throw`, `break`, `continue` | `while`, `if` / `else if` |
| `[x \| ...]` (lambda), `null`, `static`, `def f<T>(...)` | pas d'équivalent |
| `val a = if (c) { 1 } else { 2 }` | déclarer `var a : int`, puis un `if` avec deux affectations |
| `l.size` sans parenthèses | `l.size()` |
| `#[]`, `#{}` vides | `new ArrayList<T>()`, `new HashSet<T>()`, `new HashMap<K, V>()` |
| `behavior`, `space` | pas d'équivalent |
| `on Initialize [garde]`, `on Destroy [x > 0]` | seulement `on Destroy [true]` ou `[false]` |
| `uses` autre que `Lifecycle` / `Logging` | |

Certaines de ces lignes donnent en plus une erreur du Lexer ou du Parser juste après (`%` et `|` sont des caractères
inconnus du Lexer).

Il faut un espace entre `>` et `=` dans `var l : List<Integer> = ...` : collés, le Lexer lit l'opérateur `>=` (plus
long lexème) et le Parser signale une erreur.

**Handlers d'événements (niveau 4, Membre 3).** Un seul `on Ping` par agent : un deuxième donne `DUPLICATE_HANDLER` (SARL en
accepte plusieurs ; écrire un `if` dans le handler). Événement non déclaré : `UNKNOWN_SYMBOL`. Garde non booléenne :
`TYPE_MISMATCH`. Méthode `def on_Ping()` en plus du handler : `DUPLICATE_DECLARATION`, car les deux auraient le même nom en
Python. À l'exécution, les événements passent par une file : ils arrivent après la fin du handler qui les émet.

## 2. Types et valeurs

| Cas | Erreur |
|---|---|
| type inconnu (`var x : Foo`), mauvais nombre de types (`List<int, int>`) | `UNSUPPORTED_FEATURE` |
| type impossible à déduire (`var x` sans type ni valeur), `val` sans valeur | `UNSUPPORTED_FEATURE` |
| types incompatibles (`var x : int = "a"`, `if (1) { }`, `1 + "a"`, `"n=" + 1`) | `TYPE_MISMATCH` |
| littéral dans une collection déclarée (`var l : List<Integer> = #[1]`) : un littéral est immuable | `TYPE_MISMATCH` |
| `info(liste)` : l'affichage diffère entre SARL et Python | `UNSUPPORTED_FEATURE` |

- `int` est accepté là où `double` est attendu, pas l'inverse. `int` et `Integer` sont équivalents.
- `int / int` tronque vers zéro : traduit par `int(a / b)`. Pour de très grands entiers (plus de 2^53 environ), le
  calcul passe par un `float` Python et peut perdre en précision.
- Les `int` Java débordent à 2^31 ; ceux de Python n'ont pas de limite.

## 3. Variables, méthodes et `return`

| Cas | Erreur |
|---|---|
| nom non déclaré, ou utilisé hors de sa portée | `UNKNOWN_SYMBOL` |
| champ initialisé avec un champ déclaré **plus bas** | `UNKNOWN_SYMBOL` |
| deux variables locales du même nom, même dans un `if` à l'intérieur (Python n'a qu'une portée par méthode) | `DUPLICATE_DECLARATION` |
| deux méthodes du même nom (surcharge), ou un champ et une méthode du même nom | `DUPLICATE_DECLARATION` |
| modifier un `val` ou un paramètre | `IMMUTABLE_ASSIGNMENT` |
| mauvais nombre d'arguments | `WRONG_ARGUMENT_COUNT` |
| méthode avec type de retour qui ne finit pas toujours par `return` (SARL prend la dernière valeur, pas nous) | `UNSUPPORTED_FEATURE` |
| `return` du mauvais type, ou `return valeur` sans type de retour déclaré | `TYPE_MISMATCH` |
| valeur d'une méthode sans type de retour, ou de `add` / `put` | `UNSUPPORTED_FEATURE` |

- Un nom réservé en Python (`from`, `in`, `self`...) ou déjà pris par la classe `Agent` du runtime (`state`, `id`...)
  reçoit un `_` à la fin.
- `return` vide suivi d'une instruction qui commence par un nom : écrire `return;` (voir `TABLE_LL1.md`, §10).

## 4. Listes et ensembles (Membre 3)

Opérations supportées : `add`, `get` (liste seulement), `size`, `contains`. Les autres (`remove`, parcours...) donnent
`UNSUPPORTED_FEATURE`. `add` est refusé sur un littéral `#[...]` ou `#{...}` et ne s'utilise que comme instruction.

## 5. Maps (Membre 4)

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

## 6. Imports (Membre 4)

La liste blanche est dans `src/main/resources/libraryTranslation.properties`
(7 classes/interfaces Java et l'import `java.util.*` accepté dans Semantic).
Le registre est chargé depuis le classpath. Les imports sont facultatifs et
ne produisent pas de ligne Python pour les collections natives. Les autres
imports sont refusés explicitement. Les lignes commentées de la table
ne sont pas des fonctionnalités prises en charge.
IA : document rédigé avec l'aide de ChatGPT.

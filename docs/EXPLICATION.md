# Comprendre le projet

Le projet lit un petit sous-ensemble SARL et le traduit en Python. Seule la traduction est exigée ;
un petit runtime Python (`runtime/`) permet en plus d'exécuter le code généré (démarrage, `spawn`,
`killMe`, `on Destroy`).

## Le pipeline

```text
texte SARL
  -> Lexer : découpe le texte en tokens
  -> Parser : vérifie la syntaxe et construit l'arbre
  -> Semantic : vérifie les déclarations, les noms et les types, et note les types dans TypeInfo
  -> PythonGenerator : relit TypeInfo et produit le texte Python
  -> Transpiler : écrit le fichier .py
```

## Les fichiers principaux

| Fichier | Rôle |
|---|---|
| `Tag.java` | Liste les types de tokens |
| `Token.java` | Associe un type de token à son texte et à sa position |
| `Lexer.java` | Lit les caractères et produit les tokens |
| `Diagnostics.java` | Conserve les erreurs avec leur position |
| `SyntaxTree.java` | Contient les nœuds de l'arbre syntaxique |
| `Parser.java` | Analyse les tokens avec une descente récursive |
| `SymbolTable.java` | Contient les symboles déclarés |
| `Types.java` | Contient les règles de types (`int` accepté comme `double`, `ArrayList` comme `List`...) |
| `TypeInfo.java` | Transmet au générateur le type de chaque expression et le genre de chaque nom |
| `TranslationRegistry.java` | Lit la liste des imports acceptés (`libraryTranslation.properties`) |
| `Semantic.java` | Vérifie les déclarations, les portées et les types |
| `PythonGenerator.java` | Parcourt l'arbre et écrit le Python |
| `Transpiler.java` | Coordonne toutes les étapes et écrit le résultat |

Tous les fichiers Java se trouvent directement dans `src/main/java/` ou
`src/test/java/`. Ils n'utilisent aucun paquet Java afin de garder une
architecture simple.

## Exemple

Entrée SARL :

```sarl
agent A {}
agent B {}
```

Le lexer produit les tokens :

```text
AGENT, IDENTIFICATEUR(A), ACCOLADE_OUVRANTE,
ACCOLADE_FERMANTE, AGENT, IDENTIFICATEUR(B),
ACCOLADE_OUVRANTE, ACCOLADE_FERMANTE, FIN
```

Le parser construit deux nœuds `AgentNode`. Le Semantic vérifie que `A` et `B`
ne sont pas déjà déclarés plusieurs fois. Le générateur produit :

```python
# Genere par le transpileur SARL -> Python. Ne pas modifier a la main.
from sarl_runtime import Agent


class A(Agent):
    pass


class B(Agent):
    pass
```

## Exemple du niveau 2

`examples/Counter.sarl` utilise le travail des quatre membres : champs, méthode, `if` / `while` et liste.

```sarl
var count : int = 0
def increment(step : int) : int {
    var n = count + step
    count = n
    return n
}
```

devient

```python
def __init__(self, runtime=None):
    super().__init__(runtime)
    self.count = 0

def increment(self, step):
    n = self.count + step
    self.count = n
    return n
```

`count` devient `self.count` et `n` reste `n`. Le générateur ne peut pas le deviner : c'est le Semantic qui a noté
dans `TypeInfo` que `count` est un **champ** et `n` une variable **locale**.

## Gestion des erreurs

La plupart des erreurs contiennent un code, une ligne et une colonne. Le parser
utilise une récupération en mode panique : après une erreur, il avance jusqu'à un
token de synchronisation afin de continuer l'analyse.

Exemples de diagnostics :

- identifiant manquant ;
- accolade manquante ;
- déclaration non supportée ;
- double déclaration d'un agent ;
- syntaxe ou fonctionnalité non implémentée.

## Répartition

### Niveau 1

Les méthodes sont réparties entre les membres du groupe :

| Fonction | Parser | Générateur | Analyse sémantique | Test |
|---|---|---|---|---|
| Agents | `parseAgent` | `generateAgent` | doublons d'agents | `AgentTest` |
| Spawn | `parseUses`, `parseSpawn` | `generateSpawn` | type d'agent connu | `SpawnTest` |
| Initialize | `parseInitialize` | `generateInitialize` | handler unique | `InitializeTest` |
| Destroy | `parseDestroy` (garde `[true]`/`[false]`), `parseKillMe` | `generateDestroy`, `generateKillMe` | handler unique | `DestroyTest` |

### Niveau 2

| Fonction | Membre | Test |
|---|---|---|
| `var` / `val`, affectations, champs, méthodes `def`, types | 1 | `VariableMethodTest` |
| expressions, appels, `this.x`, `return` | 2 | `ExpressionTest` |
| `if` / `else` / `while`, `List`, `Set` | 3 | `ControlCollectionTest` |
| maps, imports, tokens du niveau 2 | 4 | `MapFeatureTest`, `MapImportTest`, `LexerTest` |

Le comportement à l'exécution est testé en Python dans `runtime/` (`test_sarl_spawn.py`,
`test_sarl_initialize.py`, `test_sarl_destroy.py`).

## Compiler et lancer

```bash
mvn test
mvn -q compile exec:java -Dexec.mainClass=Transpiler -Dexec.args="examples/TwoAgents.sarl generated"
python -m unittest discover -s runtime
```

Le programme affiche le chemin du fichier Python généré ou les diagnostics en cas
d'erreur.

# L'arbre syntaxique (`SyntaxTree.java`)

C'est le **contrat commun** du groupe : le Parser fabrique ces objets, le Semantic les vérifie, le
PythonGenerator les traduit. Les trois parties du programme ne se parlent qu'à travers cet arbre.
Si quelqu'un doit changer un nœud, il prévient les autres avant.

Notion classique : arbre syntaxique abstrait (AST).

## 1. À quoi ressemble un nœud (Java 11)

Le projet est en **Java 11** : les `record` (Java 16+) n'existent pas. Chaque nœud est donc une petite
classe aux champs `final`, avec une méthode de lecture par champ :

```java
public static final class InitializeNode extends Located {
    private final List<Statement> body;

    public InitializeNode(List<Statement> body, int line, int column) {
        super(line, column);                         // la position est gardée par Located
        this.body = Collections.unmodifiableList(body);
    }

    public List<Statement> body() {
        return body;
    }
}
```

- `Located` est la classe mère commune : elle garde `line` et `column` et fournit `line()` et `column()`.
- On lit un champ avec `node.body()`, `agent.name()`... (même écriture qu'avec un record).
- Les champs ne changent plus après la création, et les listes sont en lecture seule.

## 2. Les types de base

| Type | Sens |
|---|---|
| `Node` | tout nœud de l'arbre : il a une `line()` et une `column()` (pour les messages d'erreur) |
| `Statement` | une instruction à l'intérieur d'un bloc |
| `Expression` | une valeur |
| `Located` | classe mère qui stocke la position ; tous les nœuds en héritent |

## 3. Les nœuds

| Nœud | Contenu | Écrit par |
|---|---|---|
| `ProgramNode(agents)` | la liste des agents du fichier | Membre 1 |
| `AgentNode(name, members)` | le nom et les membres **dans l'ordre de déclaration** | Membre 1 |
| `UsesNode(capabilities)` | la liste des noms après `uses` (`Lifecycle`, `Logging`) | Membre 2 |
| `InitializeNode(body)` | la liste des instructions du handler | Membre 3 |
| `DestroyNode(guard, body)` | la garde (`null`, ou un `BooleanLiteral` pour `[true]` / `[false]`) et les instructions | Membre 4 |
| `InfoStatement(message)` | l'expression affichée | commun |
| `SpawnStatement(agentType, arguments)` | le nom de l'agent et les arguments **dans l'ordre** | Membre 2 |
| `KillMeStatement()` | rien (seulement la position) | Membre 4 |
| `StringLiteral(value)` | le texte sans guillemets | commun |
| `NumberLiteral(text)` | le nombre sous forme de texte (`"20"`) | commun |
| `BooleanLiteral(value)` | `true` ou `false` (garde de `on Destroy`, argument de `spawn` ou `info`) | Membre 4 |
| `VariableRef(name)` | un nom (`x`) | commun |

## 4. Exemple : l'arbre de `examples/Integration.sarl`

```text
ProgramNode
├── AgentNode "ParentAgent"
│   ├── UsesNode [Lifecycle]
│   ├── InitializeNode
│   │   ├── InfoStatement (StringLiteral "Parent started")
│   │   └── SpawnStatement ChildAgent [StringLiteral "Max", NumberLiteral "20"]
│   └── DestroyNode (guard = null)
│       └── InfoStatement (StringLiteral "Parent stopped")
└── AgentNode "ChildAgent"
    ├── InitializeNode
    │   └── InfoStatement (StringLiteral "Child started")
    └── DestroyNode (guard = null)
        └── InfoStatement (StringLiteral "Child stopped")
```

Et `on Destroy [true] { killMe }` donne `DestroyNode (guard = BooleanLiteral true)` contenant un
`KillMeStatement`.

Chaque feuille et chaque nœud garde sa ligne et sa colonne.

## 5. Comment lire l'arbre dans le code (`instanceof` + cast)

Les listes `members` et `body` contiennent des types différents. On les distingue avec
`instanceof`, puis on convertit (cast) vers le bon type :

```java
for (SyntaxTree.Node member : agent.members()) {
    if (member instanceof SyntaxTree.InitializeNode) {
        SyntaxTree.InitializeNode init = (SyntaxTree.InitializeNode) member;
        // init.body() est la liste des instructions
    }
}
```

En Java 11, `instanceof X nom` (qui teste et déclare la variable d'un coup) n'existe pas encore :
on écrit le test, puis le cast.

## 6. Modifier l'arbre

Ajouter un nœud = ajouter une petite classe dans `SyntaxTree.java` (sur le modèle de `InitializeNode` :
`extends Located`, champs `final`, une méthode de lecture par champ), puis le produire dans le Parser,
le vérifier si besoin dans le Semantic, et le traduire dans le PythonGenerator. Si un nœud existe
mais que le générateur ne le connaît pas, `generateMember` / `generateStatement` signale
`UNSUPPORTED_FEATURE` : on n'oublie jamais un nœud en silence.

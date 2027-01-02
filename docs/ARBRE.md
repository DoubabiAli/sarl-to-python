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

### Niveau 1

| Nœud | Contenu | Écrit par |
|---|---|---|
| `ProgramNode(imports, agents)` | la liste des imports et celle des agents du fichier | Membre 1 |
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

### Niveau 2

| Nœud | Contenu | Utilisé par |
|---|---|---|
| `ImportDecl(qualifiedName)` | le texte `java.util.List` | Membre 4 |
| `TypeRef(name, arguments)` | un type et ses génériques : `Map<String, Integer>` | tous |
| `VarDecl(mutable, name, type, init)` | `var` (mutable) ou `val` ; `type` et `init` peuvent valoir `null`. Champ **ou** variable locale | Membre 1 |
| `Param(name, type)` | un paramètre de méthode | Membre 1 |
| `MethodDecl(name, params, returnType, body)` | une méthode `def` ; `returnType` peut valoir `null` | Membre 1 |
| `Assign(target, value)` | `x = 1` ou `this.x = 1` | Membre 1 |
| `FieldRef(name)` | `this.x` | Membre 2 |
| `BinaryOp(op, left, right)` | `a + b`, `i < 3`... ; `op` est le texte SARL (`"&&"`) | Membre 2 |
| `UnaryOp(op, operand)` | `!x`, `-x` | Membre 2 |
| `Call(name, arguments)` | `f(1)` : méthode de l'agent | Membre 2 |
| `MemberCall(receiver, name, arguments)` | `liste.add(1)` | Membre 2 (traduit par 3 et 4) |
| `ExprStatement(expression)` | un appel utilisé comme instruction | Membre 2 |
| `ReturnStatement(value)` | `value` vaut `null` pour un `return` vide | Membre 2 |
| `IfStatement(condition, thenBody, elseBody)` | `elseBody` est vide sans `else` ; `else if` = un `IfStatement` seul dans `elseBody` | Membre 3 |
| `WhileStatement(condition, body)` | | Membre 3 |
| `ListLiteral(elements)`, `SetLiteral(elements)` | `#[1, 2]`, `#{1, 2}` | Membre 3 |
| `NewObject(type, arguments)` | `new ArrayList<Integer>()` | Membres 3 et 4 |
| `MapLiteral(entries)`, `MapEntry(key, value)` | `#{"a" -> 1}` | Membre 4 |

### Niveau 4

| Nœud | Contenu | Utilisé par |
|---|---|---|
| `EventHandler(eventName, guard, body)` | `on Ping [garde] { }` ; `guard` vaut `null` sans garde | Membre 3 |

Les parenthèses n'ont pas de nœud : `(1 + 2) * 3` est un `BinaryOp "*"` dont la partie gauche est un
`BinaryOp "+"`. C'est la **forme** de l'arbre qui garde l'ordre du calcul.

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

Au niveau 2, `while (i < 3) { i = i + 1 }` donne :

```text
WhileStatement
├── condition : BinaryOp "<" (VariableRef "i", NumberLiteral "3")
└── body
    └── Assign
        ├── target : VariableRef "i"
        └── value : BinaryOp "+" (VariableRef "i", NumberLiteral "1")
```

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

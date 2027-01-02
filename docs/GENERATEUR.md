# Le générateur de code (`PythonGenerator.java`)

Notion classique : génération de code.

## 1. À quoi ça sert

Il **parcourt l'arbre** (déjà correct) et écrit le texte Python. Règles d'or :
- il ne lit **jamais** de tokens (c'est le travail du Parser) ;
- il écrit le Python **uniquement avec `line(...)`**.

## 2. Les outils déjà écrits

| Outil | Rôle |
|---|---|
| `line("texte")` | écrit une ligne avec l'indentation courante (4 espaces par niveau) |
| `indent++` / `indent--` | entre dans un bloc (`class`, `def`, `if`) / en sort |
| `generateBlock(body)` | écrit les instructions d'un corps de méthode ; un corps vide devient `pass` |
| `generateStatement(s)` | aiguille une instruction (`info`, `if`, `return`...) vers sa méthode |
| `expression(e)` | retourne le texte Python d'une expression (`"Max"`, `20`, `True`, `x`) |
| `pythonString(texte)` | met un texte entre guillemets et protège `\`, `"`, retour à la ligne... |

Exemple d'utilisation de l'indentation :

```java
line("def on_initialize(self, occurrence):");
indent++;
generateBlock(node.body());
indent--;
```

## 3. Le parcours

```text
generate(program)
  line("from sarl_runtime import Agent")
  pour chaque agent : generateAgent(agent)
      line("class Nom(Agent):")  puis indent++
      generateConstructor(agent) : __init__ avec les champs, s'il y en a   (Membre 1)
      pour chaque membre : generateMember(member)
            UsesNode        -> rien (pas de code Python)
            InitializeNode  -> generateInitialize(...)   (Membre 3)
            DestroyNode     -> generateDestroy(...)      (Membre 4)
            VarDecl         -> rien (déjà écrit dans __init__)
            MethodDecl      -> generateMethod(...)       (Membre 1)
            autre           -> erreur UNSUPPORTED_FEATURE
      si rien n'a été écrit : line("pass")             (agent vide)
```

Une ligne vide est insérée automatiquement entre deux méthodes d'une même classe.

## 4. Ce qu'on obtient

### Niveau 1

SARL (`examples/Integration.sarl`) :

```sarl
agent ParentAgent {
    uses Lifecycle
    on Initialize {
        info("Parent started")
        spawn(typeof(ChildAgent), "Max", 20)
    }
    on Destroy {
        info("Parent stopped")
    }
}
```

Python généré :

```python
from sarl_runtime import Agent


class ParentAgent(Agent):
    def on_initialize(self, occurrence):
        self.info("Parent started")
        self.runtime.spawn(ChildAgent, "Max", 20, spawner=self)

    def on_destroy(self, occurrence):
        self.info("Parent stopped")
```

| Élément SARL | Python | Méthode | Qui |
|---|---|---|---|
| `agent A { }` | `class A(Agent):` + `pass` si vide | `generateAgent` | Membre 1 |
| `info(x)` | `self.info(x)` | `generateStatement` | commun |
| `on Initialize { ... }` | `def on_initialize(self, occurrence):` | `generateInitialize` | Membre 3 |
| `on Destroy { ... }` | `def on_destroy(self, occurrence):` | `generateDestroy` | Membre 4 |
| `on Destroy [true] { ... }` | `def on_destroy(...):` puis `if True:` et le corps en dessous | `generateDestroy` | Membre 4 |
| `killMe` | `self.runtime.stop(self)` | `generateKillMe` | Membre 4 |
| `spawn(typeof(B), a, b)` | `self.runtime.spawn(B, a, b, spawner=self)` | `generateSpawn` | Membre 2 |
| `uses Lifecycle` | rien | `generateMember` | Membre 2 |
| `true` / `false` | `True` / `False` | `expression` | commun |

### Niveau 2

| Élément SARL | Python | Méthode | Qui |
|---|---|---|---|
| champ `var x : int = 0` | `self.x = 0` dans `__init__` | `generateConstructor` | Membre 1 |
| variable locale `var n = 1` | `n = 1` | `generateVarDecl` | Membre 1 |
| `def f(a : int) : int { ... }` | `def f(self, a):` | `generateMethod` | Membre 1 |
| `x = 1` (champ), `this.x = 1` | `self.x = 1` | `generateAssign` | Membre 1 |
| `f(1)`, `this.f(1)` | `self.f(1)` | `generateCall` | Membre 2 |
| `return x` | `return x` | `generateReturn` | Membre 2 |
| `a && b`, <code>a &#124;&#124; b</code>, `!a` | `a and b`, `a or b`, `not a` | `generateBinary`, `generateUnary` | Membre 2 |
| `7 / 2` (deux `int`) | `int(7 / 2)` | `generateBinary` | Membre 2 |
| `if` / `else if` / `else` | `if` / `elif` / `else` | `generateIf` | Membre 3 |
| `while (c) { ... }` | `while c:` | `generateWhile` | Membre 3 |
| `#[1, 2]`, `#{1, 2}` | `[1, 2]`, `{1, 2}` | `generateListLiteral`, `generateSetLiteral` | Membre 3 |
| `new ArrayList<T>()`, `new HashSet<T>()` | `[]`, `set()` | `generateNew` | Membre 3 |
| `l.add(e)` | `l.append(e)` (liste), `l.add(e)` (ensemble) | `generateListSetStatement` | Membre 3 |
| `l.get(0)`, `l.size()`, `l.contains(e)` | `l[0]`, `len(l)`, `(e in l)` | `generateListSetCall` | Membre 3 |
| `#{"a" -> 1}`, `new HashMap<K, V>()` | `{"a": 1}`, `{}` | `generateMapLiteral`, `generateNewMap` | Membre 4 |
| `m.put(k, v)`, `m.get(k)`, `m.containsKey(k)` | `m[k] = v`, `m.get(k)`, `(k in m)` | `generateMapStatement`, `generateMapCall` | Membre 4 |
| `import java.util.List` | rien | | Membre 4 |

### Niveau 4

| Élément SARL | Python | Méthode | Qui |
|---|---|---|---|
| `on Ping { ... }` | `def on_Ping(self, occurrence):` | `generateEventHandler` | Membre 3 |
| `on Ping [garde] { ... }` | la même méthode, avec le corps sous `if garde:` | `generateEventHandler` | Membre 3 |

**Pourquoi les champs sont dans `__init__`.** Écrit au niveau de la classe, `l = []` serait **une seule** liste
partagée par tous les agents : un `add` chez l'un se verrait chez les autres.

**Les parenthèses.** L'arbre n'en garde aucune : `generateBinary` les remet quand un opérande est moins
prioritaire, ou de même priorité à droite. `5 - (3 - 1)` garde les siennes, `(1 * 2) + 3` devient `1 * 2 + 3`. Une
comparaison dans une comparaison en reçoit toujours, car `a < b == c` a un autre sens en Python (chaîne de
comparaisons).

**Les noms.** Un nom réservé en Python (`from`) devient `from_`. Un champ ou une méthode qui s'appelle comme un
membre de la classe `Agent` (`state`, `id`...) reçoit aussi un `_`, sinon il écraserait l'état de l'agent.

Décision du groupe : les arguments de `spawn` ne vont **pas** dans le constructeur Python. Le runtime
les donne à `on_initialize` dans `occurrence.parameters`, dans l'ordre (voir `runtime/`).

## 5. Le runtime Python (facultatif : l'exécution n'est pas exigée)

Le Python généré s'appuie sur le dossier `runtime/` :

| Fichier | Rôle | Membre |
|---|---|---|
| `sarl_runtime.py` | `Agent` (id, parent_id, state, runtime, info) et `AgentState` | 1 |
| `sarl_spawn.py` | `Runtime` : liste des agents, `spawn` (crée l'agent, garde l'UUID du parent, appelle `start`), `stop` | 2 (+ 4 pour `stop`) |
| `sarl_initialize.py` | `start` : état RUNNING, appelle `on_initialize` une fois | 3 |
| `sarl_destroy.py` | `stop` : STOPPING, `on_destroy` une fois, STOPPED ; idempotent | 4 |
| `run.py` | lance un fichier généré : `spawn` de l'agent racine, puis arrêt de tous les agents | commun |

Exécuter un fichier généré (depuis le dossier du projet, Windows ou Linux) :

```bash
python runtime/run.py generated/Integration.py ParentAgent
```

Affiche `Parent started`, `Child started`, puis à l'arrêt `Parent stopped` et `Child stopped`.

## 6. Les erreurs du générateur

Si un nœud n'est pas géré, on écrit `diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, ...)` : on
n'ignore jamais un nœud en silence, pour ne pas produire un Python incomplet.

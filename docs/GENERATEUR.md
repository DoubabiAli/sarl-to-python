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
| `generateStatement(s)` | aiguille une instruction (`info`, `spawn`, `killMe`) vers sa méthode |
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
      pour chaque membre : generateMember(member)
            UsesNode        -> rien (pas de code Python)
            InitializeNode  -> generateInitialize(...)   (Membre 3)
            DestroyNode     -> generateDestroy(...)      (Membre 4)
            autre           -> erreur UNSUPPORTED_FEATURE
      si rien n'a été écrit : line("pass")             (agent vide)
```

Une ligne vide est insérée automatiquement entre deux méthodes d'une même classe.

## 4. Ce qu'on obtient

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

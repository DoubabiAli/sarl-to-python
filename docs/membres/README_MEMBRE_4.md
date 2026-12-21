# README Membre 4 : `on Destroy` (avec garde) et `killMe`

**Statut : fait.** `on Destroy { ... }` est reconnu, vérifié et traduit en Python, avec une garde
facultative `[true]` / `[false]` (extra ajouté par le Membre 4). `killMe` est traduit vers l'API d'arrêt
du runtime, et le runtime Python arrête l'agent proprement.

```sarl
agent A {
    on Destroy [true] {
        info("bye")
        killMe
    }
}
```

devient

```python
from sarl_runtime import Agent


class A(Agent):
    def on_destroy(self, occurrence):
        if True:
            self.info("bye")
            self.runtime.stop(self)
```

---

## 1. Ce qui a été écrit

| Fichier | Méthode | Rôle |
|---|---|---|
| `Parser.java` | `parseDestroy(Token on)` | lit `Destroy`, la garde facultative `[ ... ]`, puis le bloc ; retourne un `DestroyNode(guard, body, ...)` |
| `Parser.java` | `parseBooleanExpression()` | lit `true` ou `false` et retourne un `BooleanLiteral` (sert aussi pour `true`/`false` en argument) |
| `Parser.java` | `parseKillMe()` | lit `killMe` (et un `;` facultatif), retourne un `KillMeStatement` |
| `SyntaxTree.java` | `DestroyNode(guard, body)`, `BooleanLiteral(value)`, `KillMeStatement()` | les nœuds de l'arbre |
| `PythonGenerator.java` | `generateDestroy(node)` | écrit `def on_destroy(self, occurrence):` ; avec une garde, le corps passe sous `if True:` / `if False:` |
| `PythonGenerator.java` | `generateKillMe(...)` | écrit `self.runtime.stop(self)` |
| `Semantic.java` | `checkDestroy(agent)` | au plus **un** `on Destroy` par agent, sinon `DUPLICATE_HANDLER` |
| `runtime/sarl_destroy.py` | `stop_agent(runtime, agent)` | arrêt propre de l'agent (voir §3) |
| `DestroyTest.java` | 11 tests | texte généré et erreurs |
| `runtime/test_sarl_destroy.py` | 7 tests | comportement à l'exécution |

## 2. Les règles côté transpileur

| SARL | Résultat |
|---|---|
| `on Destroy { ... }` | `def on_destroy(self, occurrence):` + le corps (`pass` si vide) |
| `on Destroy [true] { ... }` | même méthode, corps sous `if True:` |
| `on Destroy [false] { ... }` | même méthode, corps sous `if False:` (le corps ne s'exécute jamais) |
| `on Destroy [] { }` | `SYNTAX_ERROR` (garde vide) |
| `on Destroy [true { }` | `SYNTAX_ERROR` (`]` manquant) |
| `on Destroy [x] { }` | `UNSUPPORTED_FEATURE` (seules `true` et `false` sont supportées au niveau 1) |
| `on Destroy info("x")` | `MISSING_BRACE` (`{` attendu après on Destroy) |
| deux `on Destroy` dans un agent | `DUPLICATE_HANDLER` |
| `killMe` (dans n'importe quel handler) | `self.runtime.stop(self)` |

Pourquoi la garde est-elle limitée à `true` / `false` ? Une vraie garde SARL est une expression
booléenne quelconque (`[occurrence.x > 0]`). Le niveau 1 n'a pas encore d'expressions : on accepte
donc les deux seules valeurs qu'on sait traduire exactement, et on refuse le reste au lieu de
l'approcher. Les expressions arrivent au niveau 2.

## 3. Le runtime d'arrêt (`runtime/sarl_destroy.py`)

États partagés : `CREATED -> RUNNING -> STOPPING -> STOPPED`.

| Situation | Ce qui se passe |
|---|---|
| `stop` sur un agent `RUNNING` | `STOPPING`, `on_destroy` appelé **une fois** s'il existe, retrait du registre, `STOPPED` ; retourne `True` |
| `stop` répété (agent `STOPPING` ou `STOPPED`) | ne fait rien, `on_destroy` n'est pas rappelé ; retourne `False` (idempotent) |
| `stop` sur un agent `CREATED` (jamais démarré) | `InvalidStopStateError` |
| exception dans `on_destroy` | le nettoyage se termine quand même (retrait du registre, `STOPPED`), puis l'exception est relancée |
| agent sans `on Destroy` | il s'arrête normalement |
| redémarrer un agent `STOPPED` | refusé par `start` (`InvalidStartStateError`) |

`Runtime.stop(agent)` (dans `sarl_spawn.py`, la classe `Runtime` du Membre 2) appelle `stop_agent` : c'est ce qu'appelle le code
généré pour `killMe`.

## 4. Les tests

`DestroyTest.java` : handler en méthode ; corps vide → `pass` ; agent sans handler ; garde `[true]` ;
garde `[false]` ; garde vide ; garde non booléenne ; `{` manquant ; deux handlers ; `killMe` ; ordre
`on_initialize` avant `on_destroy`.

`runtime/test_sarl_destroy.py` : `killMe` arrête l'agent ; `on_destroy` une seule fois ; état `STOPPED` ;
stop répété sans second Destroy ; agent sans handler ; stop invalide sur un agent jamais démarré ;
exception pendant le nettoyage ; un agent arrêté ne redémarre pas.

```bash
mvn test -Dtest=DestroyTest
python -m unittest discover -s runtime -p "test_sarl_destroy.py"
```

## 5. Questions pour vérifier que tu maîtrises ton code (entraîne-toi pour l'oral)

1. Quelle est la différence entre `on Initialize` et `on Destroy` dans le sens SARL ? Qu'est-ce qui
   change dans ton code par rapport à celui du Membre 3 ?
2. Pourquoi `parseDestroy` reçoit-il le token `on` en paramètre ?
3. Pourquoi `[x]` donne `UNSUPPORTED_FEATURE` alors que `[]` donne `SYNTAX_ERROR` ?
4. Dans `TABLE_LL1.md`, comment la règle `⟨garde⟩ ::= ϵ` est-elle choisie ? (Le token courant est `{`,
   qui est dans `FOLLOW(⟨garde⟩)`.)
5. Pourquoi `stop` doit-il être idempotent ? Que se passerait-il si `on_destroy` était appelé deux fois ?
6. Pourquoi utiliser `try` / `finally` dans `stop_agent` ?
7. Pourquoi y a-t-il une ligne vide entre `on_initialize` et `on_destroy` dans le Python ? (C'est
   `generateAgent` qui l'insère.)

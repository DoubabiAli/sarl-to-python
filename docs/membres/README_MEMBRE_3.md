# README Membre 3 : `on Initialize`

**Statut : fait.** `on Initialize { ... }` est reconnu, vérifié et traduit en Python, et le runtime
appelle automatiquement le handler au démarrage de l'agent.

```sarl
agent A { on Initialize { info("hi") } }
```

devient

```python
from sarl_runtime import Agent


class A(Agent):
    def on_initialize(self, occurrence):
        self.info("hi")
```

---

## 1. Ce qui a été écrit

| Fichier | Méthode | Rôle |
|---|---|---|
| `Parser.java` | `parseInitialize(Token on)` | lit `Initialize`, refuse une garde `[...]`, lit le bloc avec `parseBlock()` ; retourne un `InitializeNode` |
| `PythonGenerator.java` | `generateInitialize(node)` | écrit `def on_initialize(self, occurrence):` puis le corps (`pass` si vide) |
| `Semantic.java` | `checkInitialize(agent)` | au plus **un** `on Initialize` par agent, sinon `DUPLICATE_HANDLER` |
| `runtime/sarl_initialize.py` | `start(agent, params, spawner)`, `Occurrence` | démarrage automatique de l'agent |
| `InitializeTest.java` | 5 tests | texte généré et erreurs |
| `runtime/test_sarl_initialize.py` | 5 tests | comportement à l'exécution |

Entrée de `parseInitialize` : le `on` est déjà consommé (paramètre `on`, qui donne la position du
nœud), le token courant est `Initialize`.

## 2. Les règles côté transpileur

| SARL | Résultat |
|---|---|
| `on Initialize { info("hi") }` | `def on_initialize(self, occurrence):` puis `self.info("hi")` |
| `on Initialize { }` | `def on_initialize(self, occurrence):` puis `pass` |
| agent sans `on Initialize` | pas de méthode `on_initialize`, pas d'erreur |
| `on Initialize [x] { }` | `UNSUPPORTED_FEATURE` (handler gardé non supporté) |
| deux `on Initialize` dans un agent | `DUPLICATE_HANDLER` |

## 3. Le runtime de démarrage (`runtime/sarl_initialize.py`)

`start(agent, params, spawner)` :

1. refuse un agent qui n'est pas `CREATED` (déjà démarré, ou arrêté : un agent `STOPPED` ne reprend
   pas) avec `InvalidStartStateError` ;
2. passe l'agent à `RUNNING` ;
3. crée l'`Occurrence` : `occurrence.parameters` (arguments du `spawn`, dans l'ordre) et
   `occurrence.spawner` (UUID du parent, `None` pour l'agent racine) ;
4. appelle `on_initialize(occurrence)` **une seule fois**, s'il existe.

Simplification documentée du niveau 1 : tout est **synchrone** (pas de file d'événements, pas de
thread par agent). `start` est appelé par `Runtime.spawn` du Membre 2 : on n'appelle jamais
`on_initialize` à la main.

## 4. Les tests

`InitializeTest.java` : handler en méthode ; corps vide → `pass` ; agent sans handler ; handler gardé ;
deux handlers.

`runtime/test_sarl_initialize.py` : handler appelé une fois et agent `RUNNING` ; paramètres dans l'ordre ;
UUID du parent transmis ; agent racine sans parent ; agent sans handler.

```bash
mvn test -Dtest=InitializeTest
python -m unittest discover -s runtime -p "test_sarl_initialize.py"
```

## 5. Questions pour vérifier que tu maîtrises ton code (entraîne-toi pour l'oral)

1. Que se passe-t-il, étape par étape, pour `agent A { on Initialize { info("hi") } }` ?
2. Pourquoi a-t-on un `InitializeNode` dans l'arbre et pas directement du texte Python ?
3. Que fait `expect` et que fait `match` ? Dans quel cas utilise-t-on l'un ou l'autre ?
4. Pourquoi refuse-t-on `on Initialize [x] { }` au lieu de l'ignorer ?
5. Pourquoi la vérification des doublons est-elle dans le Semantic et pas dans le Parser ?
6. Dans la grammaire, pourquoi `on` est-il factorisé (`<membre> -> on <handler>`) ? (Voir
   `docs/TABLE_LL1.md`, §02.)
7. Que contiennent `occurrence.parameters` et `occurrence.spawner` ? Pourquoi `start` refuse-t-il un
   agent qui n'est pas `CREATED` ?

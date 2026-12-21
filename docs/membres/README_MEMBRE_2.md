# README Membre 2 : `uses Lifecycle` et `spawn`

**Statut : fait** (branche `membre2-spawn`, fusionnée dans `main` par la PR #5, puis passée en Java 11).
`uses` est reconnu, `spawn(typeof(X), args...)` est reconnu, vérifié et traduit, et le runtime Python
crée réellement l'agent avec un UUID et ses paramètres.

```sarl
agent ParentAgent {
    uses Lifecycle
    on Initialize {
        spawn(typeof(ChildAgent), "Max", 20)
    }
}
agent ChildAgent {}
```

devient, dans le Python :

```python
class ParentAgent(Agent):
    def on_initialize(self, occurrence):
        self.runtime.spawn(ChildAgent, "Max", 20, spawner=self)
```

---

## 1. Ce qui a été écrit

| Fichier | Méthode | Rôle |
|---|---|---|
| `Parser.java` | `parseUses()` | lit `uses` puis un ou plusieurs noms séparés par des virgules ; retourne un `UsesNode` |
| `Parser.java` | `checkCapacity(name)` | refuse une capacité autre que `Lifecycle` / `Logging` (ajout de la fin du niveau 1) |
| `Parser.java` | `parseSpawn()` | lit `spawn ( typeof ( Nom ) , arg1 , arg2 ... )` ; retourne un `SpawnStatement` |
| `PythonGenerator.java` | `generateSpawn(...)` | écrit `self.runtime.spawn(Nom, arg1, arg2, spawner=self)` |
| `Semantic.java` | boucle dans `checkAgent` + `checkSpawn(statement, global)` | l'agent visé doit être déclaré dans le fichier, sinon `UNKNOWN_AGENT_TYPE` |
| `runtime/sarl_spawn.py` | classe `Runtime`, méthode `spawn(...)` | instancie l'agent, liste des agents, UUID du parent, puis `start` du Membre 3 |
| `SpawnTest.java` | 9 tests | texte généré et erreurs |
| `runtime/test_sarl_spawn.py` | 6 tests | comportement à l'exécution |

`uses` ne produit aucune ligne Python : c'est seulement un nœud de l'arbre (`generateMember` l'ignore).

Passage en Java 11 : dans `Semantic.java`, `instanceof SyntaxTree.InitializeNode init` est devenu
`instanceof SyntaxTree.InitializeNode` suivi d'un cast ; dans `SpawnTest.java`, les blocs de texte
`"""..."""` sont devenus des chaînes avec `"\n"`. La logique n'a pas changé.

## 2. Les règles côté transpileur

| SARL | Résultat |
|---|---|
| `uses Lifecycle` / `uses Lifecycle, Logging` | accepté, aucun code Python |
| `uses` sans nom, ou `uses Lifecycle,` | `SYNTAX_ERROR` |
| `uses Behaviors` (autre capacité) | `UNSUPPORTED_FEATURE` |
| `spawn(typeof(C))` | `self.runtime.spawn(C, spawner=self)` |
| `spawn(typeof(C), "Max", 20, true)` | `self.runtime.spawn(C, "Max", 20, True, spawner=self)` : arguments **dans l'ordre** |
| `spawn(ChildAgent)` sans `typeof`, `spawn(3, typeof(C))` | `MALFORMED_SPAWN` (`'typeof' attendu`) |
| `spawn(typeof(C)` (parenthèse manquante), `spawn(typeof())` | `MALFORMED_SPAWN` |
| `spawnInContext(...)` | `UNSUPPORTED_FEATURE` (instruction non supportée) |
| `spawn(typeof(Ghost))` avec `Ghost` jamais déclaré | `UNKNOWN_AGENT_TYPE` (« Agent inconnu : Ghost ») |

Pourquoi le Semantic fait deux passes : `spawn(typeof(ChildAgent))` est valide même si `ChildAgent` est
déclaré **plus bas**. La passe 1 déclare tous les agents dans la `SymbolTable`, la passe 2 peut donc
faire `global.get("ChildAgent")`.

Décision du groupe : les arguments ne vont **pas** dans le constructeur Python. `spawner=self` donne
au runtime l'agent parent.

## 3. Le runtime de création (`runtime/sarl_spawn.py`)

`Runtime.spawn(ChildAgent, "Max", 20, spawner=self)` :

1. vérifie que `ChildAgent` est bien une classe d'agent (sous-classe de `Agent`), sinon `TypeError` ;
2. crée l'instance avec `runtime=self` ; l'UUID (`uuid.uuid4()`) est donné par `Agent.__init__` ;
3. ajoute l'agent à `self.agents` (liste minimale, pas de routage de messages) ;
4. récupère l'UUID du parent (`spawner.id`, ou `None` pour l'agent racine) et le garde dans
   `agent.parent_id` ;
5. appelle `start(agent, args, parent_id)` du Membre 3 : état `RUNNING`, puis `on_initialize` une fois,
   avec `occurrence.parameters == ["Max", 20]` et `occurrence.spawner == UUID du parent`.

La même classe `Runtime` a aussi `stop(agent)` (Membre 4, pour `killMe`), qui appelle `stop_agent`
de `sarl_destroy.py` et retire l'agent de la liste.

## 4. Les tests

`SpawnTest.java` : agent connu → appel généré ; arguments dans l'ordre ; agent inconnu et `spawn` sans
`typeof` ; argument booléen ; `spawn` dans `on Destroy` vérifié ; agent déclaré plus bas ; `spawn` mal
fermé ; `uses` sans code ; capacité inconnue.

`runtime/test_sarl_spawn.py` : deux UUID différents ; UUID du parent et paramètres transmis ; instance
réelle ; l'enfant garde l'UUID de son parent ; agent racine sans parent ; type inconnu rejeté.

```bash
mvn test -Dtest=SpawnTest
python -m unittest discover -s runtime -p "test_sarl_spawn.py"
```

## 5. Questions pour vérifier que tu maîtrises ton code (entraîne-toi pour l'oral)

1. Pourquoi a-t-on besoin d'une table des symboles pour `spawn` ?
2. Pourquoi deux passes dans `Semantic.analyze` ?
3. Que contient `SpawnStatement` et pourquoi garder les arguments **dans l'ordre** ?
4. Que fait `uses Lifecycle` dans le Python généré ? (Rien : c'est seulement un nœud d'arbre.)
5. Pourquoi signaler une variante non supportée plutôt que de l'ignorer ?
6. Quelle est la différence entre `MALFORMED_SPAWN` et `UNKNOWN_AGENT_TYPE` ? Lequel vient du Parser, lequel du Semantic ?
7. Pourquoi les paramètres passent-ils par `occurrence.parameters` et pas par le constructeur ?

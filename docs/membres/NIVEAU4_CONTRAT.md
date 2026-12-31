# Niveau 4 (le dernier) : événements, capacités et skills

À lire par **les quatre membres avant d'écrire du code**. Même méthode qu'au niveau 2 : un squelette commun qui
compile, puis chacun remplit **uniquement ses méthodes**. Objectif : **projet fini le vendredi 8 janvier**, avec le
week-end des 9 et 10 comme marge.

IA : contrat rédigé avec l'aide de Claude, à relire et à valider par le groupe.

## 1. Qui fait quoi

| Membre | Mission | Temps estimé | Fiche |
|---|---|---|---|
| 1 (Hamza) | déclaration `event` ; reprendre `var` / `val` / `def`, encore provisoires | 5 h | `NIVEAU4_MEMBRE_1.md` |
| 2 (Nour) | `emit(new Ping(1))`, `occurrence.champ`, exemple commun, grammaire | 5 h | `NIVEAU4_MEMBRE_2.md` |
| 3 (Ali) | squelette commun, `on Ping [garde] { }`, distribution des événements dans le runtime | 6 h | `NIVEAU4_MEMBRE_3.md` |
| 4 (Nouhaila) | `capacity`, `skill`, `setSkill`, appel d'une fonction de capacité | 6 à 7 h | `NIVEAU4_MEMBRE_4.md` |

La partie du Membre 4 ne dépend pas des trois autres. Si elle n'est pas prête à temps, le projet reste complet sans elle.

## 2. Le planning

| Quand | Quoi | Qui |
|---|---|---|
| vendredi 1er janvier | `git pull`, lire ce contrat et sa fiche, valider les noms | tous |
| samedi 2, avant midi | squelette fusionné dans `main` (§5) | 3 |
| samedi 2 à mardi 5 | chacun code et teste sur sa branche | tous |
| **mardi 5 au soir** | **les 4 Pull Requests sont ouvertes** | tous |
| mercredi 6 | relecture croisée, puis fusion dans l'ordre 1, 3, 2, 4 | tous |
| jeudi 7 | exemple complet (§7), documentation, `mvn clean test` sur `main` | tous |
| **vendredi 8** | **dernière version** ; répétition de l'oral (`docs/PRESENTATION.md`) | tous |
| 9 et 10 janvier | marge : corrections seulement, aucune nouvelle fonction | |

**Règle pour tenir la date** : ce qui n'est pas vert mercredi soir n'entre pas dans `main`. On garde alors l'erreur
`UNSUPPORTED_FEATURE` et on l'écrit dans les limites.

Relecture croisée : 1 relit 2, 2 relit 3, 3 relit 4, 4 relit 1.

## 3. Le sous-ensemble SARL

| Construction | Exemple | Qui |
|---|---|---|
| événement | `event Hello` ; `event Ping { val value : int }` | 1 |
| émettre | `emit(new Ping(1))` ; `emit(new Hello())` | 2 |
| lire l'événement reçu | `occurrence.value` | 2 |
| réagir | `on Ping { ... }` ; `on Ping [occurrence.value > 3] { ... }` | 3 |
| capacité | `capacity Calc { def add(a : int, b : int) : int }` | 4 |
| skill | `skill BasicCalc implements Calc { def add(a : int, b : int) : int { return a + b } }` | 4 |
| utiliser | `uses Calc`, puis `setSkill(new BasicCalc())`, puis `add(1, 2)` | 4 |

`uses DefaultContextInteractions` (nécessaire pour `emit` en SARL) est accepté, mais facultatif, comme `Lifecycle`.

**Hors sous-ensemble** (`UNSUPPORTED_FEATURE`) : constructeur `new(...)` écrit dans un `event`, `extends`, événement
générique, `emit` avec autre chose que `new ...`, `emit` avec un filtre de destinataires, `occurrence` tout seul,
`occurrence.x` dans `on Initialize` ou `on Destroy`, garde sur `on Initialize`, champs dans un `skill`, `getSkill`,
`setSkill(s, Cap)`, `behavior`, `space`.

Simplifications **à connaître pour l'oral** :

- SARL crée lui-même le constructeur d'un événement à partir de ses champs. Chez nous : un paramètre par champ
  **sans valeur**, dans l'ordre de déclaration, tous obligatoires.
- Un seul handler par événement et par agent (SARL en accepte plusieurs). Sinon : `DUPLICATE_HANDLER`. On écrit un
  `if` dans le handler à la place.
- `emit` envoie à **tous** les agents, y compris celui qui émet : c'est la règle de SARL.

## 4. Tokens, nœuds et codes d'erreur (écrits dans le squelette)

**Mots réservés** : `event` `EVENT`, `emit` `EMIT`, `occurrence` `OCCURRENCE`, `capacity` `CAPACITY`, `skill` `SKILL`,
`implements` `IMPLEMENTS`, `setSkill` `SETSKILL`.

| Nœud | Champs | Qui |
|---|---|---|
| `EventDecl` | `name`, `fields` (liste de `VarDecl`) | 1 |
| `EmitStatement` (Statement) | `event` (un `NewObject`) | 2 |
| `OccurrenceField` (Expression) | `name` : c'est `occurrence.nom` | 2 |
| `EventHandler` | `eventName`, `guard` (peut être `null`), `body` | 3 |
| `CapacityDecl` | `name`, `functions` (liste de `MethodDecl` au corps vide) | 4 |
| `SkillDecl` | `name`, `capacityName`, `methods` (liste de `MethodDecl`) | 4 |
| `SetSkillStatement` (Statement) | `skill` (un `NewObject`) | 4 |

`ProgramNode` reçoit trois listes : `events`, `capacities`, `skills`. Les anciens constructeurs restent.

**Codes** : on réutilise les codes existants, plus **un** nouveau : `MISSING_IMPLEMENTATION` (un skill n'écrit pas toutes
les fonctions de sa capacité). Un événement, une capacité ou un skill inconnu donne `UNKNOWN_SYMBOL`.

## 5. Le squelette commun (Membre 3, samedi avant midi)

Il compile, ne casse aucun des 131 tests, et contient :

| Fichier | Contenu |
|---|---|
| `Tag`, `Lexer`, `SyntaxTree`, `Diagnostics` | tout le §4 |
| `Parser` | aiguillages et ensembles de synchronisation (ci-dessous), méthodes `notImplemented` |
| `Semantic` | les attributs partagés, l'ordre des passes, méthodes vides |
| `PythonGenerator` | aiguillages, méthodes vides, ligne `import` (§6) |

**Aiguillages du Parser.** Fichier : `EVENT`, `CAPACITY`, `SKILL`, `AGENT`. Membre d'agent : après `on`, un `ID` mène à
`parseEventHandler(on)`. Instruction : `EMIT`, `SETSKILL`. Valeur : `OCCURRENCE`. Les quatre mots du fichier entrent dans
la synchronisation du fichier, `EMIT` et `SETSKILL` dans celle des instructions et dans `startsKeywordStatement()`.

**Attributs partagés de `Semantic`** (c'est par eux que les parties communiquent) :

| Attribut | Rempli par | Lu par |
|---|---|---|
| `Map<String, SyntaxTree.EventDecl> events` | 1 | 2, 3 |
| `Map<String, SymbolTable> eventFields` : la portée des champs de chaque événement | 1 | 2 |
| `SyntaxTree.EventDecl currentEvent` : l'événement du handler en cours, sinon `null` | 3 | 2 |
| `Map<String, SyntaxTree.CapacityDecl> capacities`, `Map<String, SyntaxTree.SkillDecl> skills` | 4 | 4 |

**Ordre des passes** : imports, puis agents, événements, capacités, skills (déclarations), puis le contenu des skills et
des agents. Un événement peut ainsi être utilisé avant sa déclaration dans le fichier.

| Classe | 1 | 2 | 3 | 4 |
|---|---|---|---|---|
| `Parser` | `parseEvent` | `parseEmit`, `parseOccurrence` | `parseEventHandler` | `parseCapacity`, `parseSkill`, `parseSetSkill` |
| `Semantic` | `declareEvent` | `checkEmit`, `typeOfOccurrenceField` | `checkEventHandlers`, `checkEventHandler` | `declareCapacity`, `declareSkill`, `checkSkill`, `checkUses`, `checkSetSkill`, `checkCapacityCall` |
| `PythonGenerator` | `generateEvent` | `generateEmit`, `generateOccurrenceField` | `generateEventHandler` | `generateSkill`, `generateSetSkill`, `generateCapacityCall` |
| tests | `EventTest` | `EmitTest` | `EventHandlerTest` | `CapacitySkillTest` |

## 6. Le Python généré

| SARL | Python |
|---|---|
| `event Hello` | `class Hello(Event):` puis `pass` |
| `event Ping { val value : int }` | `class Ping(Event):`, puis `def __init__(self, value):`, puis `self.value = value` |
| champ avec valeur : `val unit = "s"` | `self.unit = "s"` dans `__init__`, sans paramètre |
| `emit(new Ping(1))` | `self.runtime.emit(Ping(1))` |
| `occurrence.value` | `occurrence.value` |
| `on Ping { ... }` | `def on_Ping(self, occurrence):` |
| `on Ping [garde] { ... }` | la même méthode, avec le corps sous `if garde:` |
| `capacity Calc { ... }` | rien : elle sert seulement aux vérifications |
| `skill BasicCalc implements Calc` | `class BasicCalc(Skill):`, puis `capacity = "Calc"`, puis les méthodes |
| `setSkill(new BasicCalc())` | `self.set_skill(BasicCalc())` |
| `add(1, 2)`, fonction de `Calc` | `self.get_skill("Calc").add(1, 2)` |

- Ordre dans le fichier : événements, skills, agents.
- **La ligne `import` ne change pas** quand le programme n'utilise rien du niveau 4 : les anciens tests restent verts.
  Sinon : `from sarl_runtime import Agent, Event`, `Agent, Skill` ou `Agent, Event, Skill`.
- Agents, événements, capacités et skills partagent les mêmes noms. Deux fois le même nom, ou un nom pris par le runtime
  (`Agent`, `Event`, `Skill`) : `DUPLICATE_DECLARATION`.

**Runtime (facultatif pour le professeur).** `emit` met l'événement dans une **file**. `Runtime.run()` la vide ensuite :
chaque événement est donné à tous les agents vivants. Un événement émis dans `on Initialize` arrive donc après la fin de
`on Initialize`, même chez un agent créé entre-temps.

## 7. L'exemple que tout le groupe doit pouvoir transpiler

SARL (`examples/PingPong.sarl`, écrit par le Membre 2) :

```sarl
event Ping {
    val value : int
}
event Pong {
    val value : int
}

capacity Calc {
    def add(a : int, b : int) : int
}
skill BasicCalc implements Calc {
    def add(a : int, b : int) : int {
        return a + b
    }
}

agent Receiver {
    uses DefaultContextInteractions, Logging, Calc
    on Initialize {
        setSkill(new BasicCalc())
    }
    on Ping [occurrence.value < 3] {
        info("ping")
        emit(new Pong(add(occurrence.value, 1)))
    }
}

agent Sender {
    uses DefaultContextInteractions, Lifecycle, Logging
    on Initialize {
        spawn(typeof(Receiver))
        emit(new Ping(0))
    }
    on Pong {
        info("pong")
        emit(new Ping(occurrence.value))
    }
}
```

Python attendu :

```python
from sarl_runtime import Agent, Event, Skill


class Ping(Event):
    def __init__(self, value):
        self.value = value


class Pong(Event):
    def __init__(self, value):
        self.value = value


class BasicCalc(Skill):
    capacity = "Calc"

    def add(self, a, b):
        return a + b


class Receiver(Agent):
    def on_initialize(self, occurrence):
        self.set_skill(BasicCalc())

    def on_Ping(self, occurrence):
        if occurrence.value < 3:
            self.info("ping")
            self.runtime.emit(Pong(self.get_skill("Calc").add(occurrence.value, 1)))


class Sender(Agent):
    def on_initialize(self, occurrence):
        self.runtime.spawn(Receiver, spawner=self)
        self.runtime.emit(Ping(0))

    def on_Pong(self, occurrence):
        self.info("pong")
        self.runtime.emit(Ping(occurrence.value))
```

À l'exécution : `ping` puis `pong`, trois fois. La garde arrête ensuite l'échange.

## 8. Une Pull Request est prête quand

1. `mvn clean test` est vert, avec **ses** nouveaux tests et tous les anciens.
2. Chaque cas refusé donne une erreur avec ligne et colonne.
3. Le Python généré passe `python runtime/check_generated.py`.
4. Les lignes de sa partie sont ajoutées dans `GRAMMAIRE.md`, `ARBRE.md`, `GENERATEUR.md` et `NIVEAU2_LIMITES.md`.
5. Chaque endroit où une IA a servi porte un commentaire `// IA : ...`.
6. L'auteur **sait expliquer chaque ligne** : l'oral porte sur tout le projet.

Rappel : **Java 11** (pas de `record`, de `instanceof Type nom` ni de `switch ->`).

## Sources (documentation officielle SARL)

- Événements : https://www.sarl.io/docs/official/lang/aop/Event.html
- Agents, handlers, `setSkill` : https://www.sarl.io/docs/official/lang/aop/Agent.html
- `emit` : https://www.sarl.io/docs/official/lang/aop/DefaultContextInteractions.html
- Capacités : https://www.sarl.io/docs/official/lang/aop/Capacity.html
- Skills : https://www.sarl.io/docs/official/lang/aop/Skill.html

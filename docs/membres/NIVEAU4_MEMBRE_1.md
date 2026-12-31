# Niveau 4, Membre 1 (Hamza) : `event`, et reprise de `var` / `val` / `def`

Lis d'abord `NIVEAU4_CONTRAT.md`. Branche : `membre1-event`, créée depuis `main` après la fusion du squelette.
Temps estimé : 5 h. **Pull Request ouverte mardi 5 janvier au soir. Ta partie est fusionnée en premier.**

IA : fiche rédigée avec l'aide de Claude.

## Partie A : reprendre ton code du niveau 2 (2 h)

`var`, `val`, les affectations et `def` marchent, mais c'est une version provisoire. **Tu devras l'expliquer à l'oral.**

1. Cherche `MEMBRE 1 (PROVISOIRE)` dans `Parser`, `Semantic` et `PythonGenerator`.
2. Lis chaque méthode. Simplifie ou réécris ce que tu veux ; les tests doivent rester verts.
3. Remplace `(PROVISOIRE)` par ta relecture, en gardant le commentaire `// IA :`.
4. Relis `docs/TABLE_LL1.md`, surtout le §10 (le cas de `return`).

## Partie B : `event` (3 h)

```sarl
event Hello
event Ping {
    val value : int
    val unit = "s"
}
```

devient

```python
class Hello(Event):
    pass


class Ping(Event):
    def __init__(self, value):
        self.value = value
        self.unit = "s"
```

| Fichier | Méthode | À faire |
|---|---|---|
| `Parser` | `parseEvent()` | `event`, un nom, puis **facultatif** `{ champs }`. Chaque champ se lit avec ton `parseVarDecl()`. Autre chose dans le bloc : `UNSUPPORTED_FEATURE` |
| `Semantic` | `declareEvent(event)` | refuser un nom déjà pris ; déclarer les champs dans une nouvelle portée ; remplir `events` et `eventFields` |
| `PythonGenerator` | `generateEvent(event)` | un paramètre par champ **sans valeur**, dans l'ordre, puis une ligne `self.x = ...` par champ |

**Pièges**

- `AgentTest` vérifie aujourd'hui que `event Ping` est refusé. Quand `event` marche, remplace dans ce test `event Ping` par
  `behavior B { }`, qui reste hors du sous-ensemble.
- `declareVariable` refuse un `val` sans valeur. Dans un événement, c'est pourtant le cas normal : la valeur arrive par
  le constructeur. Il faut traiter ce cas à part, et exiger alors un type.
- Avant de calculer le type d'une valeur de champ, `agentMembers` doit désigner la portée de l'événement. Sinon il vaut
  `null` et `this.x` provoque une exception Java.
- Un nom réservé en Python (`from`) passe par `pyName`, pour le champ **et** pour le paramètre.

## Tests (`EventTest.java`)

| Cas | Attendu |
|---|---|
| `event Hello` ; `event Hello { }` | `class Hello(Event):` et `pass` |
| un champ, deux champs, un champ avec valeur | l'ordre des paramètres est respecté |
| champ `val from : int` | `from_` partout |
| programme sans événement | la ligne `import` n'a pas changé |
| deux événements du même nom ; un événement et un agent du même nom ; `event Agent` | `DUPLICATE_DECLARATION` |
| deux champs du même nom | `DUPLICATE_DECLARATION` |
| `val x` sans type ni valeur | `UNSUPPORTED_FEATURE` |
| `new(...)` ou `def` dans l'événement ; `event B extends A` | `UNSUPPORTED_FEATURE` |
| `event { }` | `MISSING_IDENTIFIER` |

## Questions possibles à l'oral

- Pourquoi les événements sont-ils déclarés **avant** de vérifier les agents ?
- D'où vient le constructeur Python, alors que le SARL n'en écrit pas ?
- Quelle différence entre un champ, un paramètre et une variable locale dans la table des symboles ?

# Niveau 4, Membre 2 (Nour) : `emit`, `occurrence.champ` et l'exemple commun

Lis d'abord `NIVEAU4_CONTRAT.md`. Branche : `membre2-emit`, créée depuis `main` après la fusion du squelette.
Temps estimé : 5 h. **Pull Request ouverte mardi 5 janvier au soir.** Ta partie est fusionnée après les Membres 1 et 3.

IA : fiche rédigée avec l'aide de Claude.

## Partie A : relire tes expressions du niveau 2 (1 h)

Tes appels, `return` et le typage ont été complétés avec une IA. Lis la section `MEMBRE 2` de `Parser`, `Semantic` et
`PythonGenerator` : **tu devras l'expliquer à l'oral.**

## Partie B : `emit` et `occurrence` (3 h)

```sarl
on Pong {
    emit(new Ping(occurrence.value + 1))
}
```

devient

```python
def on_Pong(self, occurrence):
    self.runtime.emit(Ping(occurrence.value + 1))
```

| Fichier | Méthode | À faire |
|---|---|---|
| `Parser` | `parseEmit()` | `emit ( valeur )`, `;` facultatif. La valeur doit être un `NewObject`, sinon `UNSUPPORTED_FEATURE` |
| `Parser` | `parseOccurrence()` | `occurrence . nom`. `occurrence` seul : `UNSUPPORTED_FEATURE` |
| `Parser` | `checkCapacity` | accepter aussi `DefaultContextInteractions` (le Membre 4 reprend ensuite cette vérification) |
| `Semantic` | `checkEmit` | l'événement existe (`events`) ; un argument par champ sans valeur ; bons types |
| `Semantic` | `typeOfOccurrenceField` | chercher le champ dans `eventFields`, pour l'événement `currentEvent` |
| `PythonGenerator` | `generateEmit`, `generateOccurrenceField` | voir le contrat, §6 |

**Conseils**

- `checkEmit` ressemble à ton `checkCall` : même comptage, mêmes comparaisons avec `Types.isAssignable`.
- Appelle `typeOf` sur **chaque argument**, même s'il y a déjà une erreur : le générateur a besoin de ces types.
- `currentEvent` vaut `null` hors d'un handler d'événement : `occurrence.x` donne alors `UNSUPPORTED_FEATURE`.
- Pour avancer sans les Membres 1 et 3, écris d'abord les tests du Parser. Tu peux aussi travailler sur une copie de
  leurs branches dès qu'elles sont poussées.

## Partie C : l'exemple commun et la grammaire (1 h, après la fusion de mercredi)

1. Écrire `examples/PingPong.sarl` (contrat, §7) et un test qui compare avec le Python attendu.
2. Vérifier que `GRAMMAIRE.md` contient les règles des quatre membres, et ajouter les nouvelles lignes FIRST dans
   `TABLE_LL1.md`. Toutes commencent par un mot réservé différent : la grammaire ne gagne aucun nouveau conflit.

## Tests (`EmitTest.java`)

| Cas | Attendu |
|---|---|
| `emit(new Hello())` ; `emit(new Ping(1))` | `self.runtime.emit(Hello())` ; `self.runtime.emit(Ping(1))` |
| `emit` dans un `if`, dans une méthode `def` | la bonne indentation |
| `occurrence.value` dans une condition, un calcul, un argument | `occurrence.value` |
| `emit(new Inconnu())` | `UNKNOWN_SYMBOL` |
| mauvais nombre d'arguments ; mauvais type | `WRONG_ARGUMENT_COUNT` ; `TYPE_MISMATCH` |
| `emit(1)` ; `emit(x)` | `UNSUPPORTED_FEATURE` |
| champ inconnu : `occurrence.zzz` | `UNKNOWN_SYMBOL` |
| `occurrence.value` dans `on Initialize` ou dans une méthode | `UNSUPPORTED_FEATURE` |
| `emit(new Ping(1)` | `SYNTAX_ERROR` |

## Questions possibles à l'oral

- Comment sait-on que `occurrence.value` est un `int` ?
- Pourquoi `1 + 2 * 3` donne-t-il le bon arbre sans table de priorités dans le Parser ?
- Quel est le seul cas non LL(1) de la grammaire, et comment est-il résolu ?

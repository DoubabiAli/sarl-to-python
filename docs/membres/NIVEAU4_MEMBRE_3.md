# Niveau 4, Membre 3 (Ali) : squelette commun, `on Ping [garde]` et runtime

Lis d'abord `NIVEAU4_CONTRAT.md`. Temps estimé : 6 h, dont 2 h pour le squelette. **Le squelette bloque les trois
autres : il doit être dans `main` samedi 2 janvier avant midi.** Pull Request de ta mission : mardi 5 au soir.

IA : fiche rédigée avec l'aide de Claude.

## Partie A : le squelette (2 h, branche `niveau4-squelette`)

Tout est listé dans le contrat, §4 et §5. Vérifications avant de fusionner :

1. `mvn clean test` : les 131 tests passent toujours.
2. `event Ping` donne l'erreur `UNSUPPORTED_FEATURE` « pas encore implémenté... [TODO Membre 1] », sans exception Java.
3. Les anciens constructeurs de `ProgramNode` existent encore.

Ensuite, préviens les trois autres.

## Partie B : `on Ping [garde] { ... }` (2 h, branche `membre3-event-handler`)

```sarl
on Ping [occurrence.value > 3] {
    info("grand")
}
```

devient

```python
def on_Ping(self, occurrence):
    if occurrence.value > 3:
        self.info("grand")
```

| Fichier | Méthode | À faire |
|---|---|---|
| `Parser` | `parseEventHandler(on)` | le nom, puis une garde facultative `[ expression ]`, puis `parseBlock()`. `[]` vide : `SYNTAX_ERROR` |
| `Semantic` | `checkEventHandlers(agent)` | au plus un handler par événement : `DUPLICATE_HANDLER`. Une méthode `def on_Ping` en plus du handler : `DUPLICATE_DECLARATION` |
| `Semantic` | `checkEventHandler(...)` | l'événement existe ; mettre `currentEvent` ; la garde est un `boolean` ; `checkBlock` ; remettre `currentEvent` à `null` |
| `PythonGenerator` | `generateEventHandler` | comme `generateInitialize`, avec un `if` si une garde est présente |

**Conseils**

- Pour la garde, réutilise ton `checkCondition` (celui de `if` et `while`).
- Remets toujours `currentEvent` à `null` après le handler, sinon `occurrence.x` serait accepté dans une méthode.
- Sans le Membre 2, teste avec `[true]` et `[1 < 2]`.

## Partie C : le runtime (2 h)

| Fichier | À écrire |
|---|---|
| `sarl_runtime.py` | la classe `Event` (vide) |
| `sarl_events.py` (nouveau) | `dispatch(runtime, event)` : appelle `on_<NomEvenement>` chez chaque agent vivant |
| `sarl_spawn.py` | une file `self.events`, `emit(event)` qui ajoute, `run(max_events=1000)` qui vide la file |
| `run.py` | appeler `runtime.run()` après le premier `spawn`, avant d'arrêter les agents |

- Copie la liste des agents avant de la parcourir : un handler peut faire `spawn` ou `killMe`.
- Avant chaque appel, vérifie que l'agent est encore `RUNNING`.
- `max_events` évite une boucle infinie si deux agents se répondent sans fin : au-delà, on lève une erreur claire.

## Tests

`EventHandlerTest.java` :

| Cas | Attendu |
|---|---|
| handler sans garde, avec garde, corps vide | `def on_Ping(self, occurrence):`, `if ...:`, `pass` |
| événement déclaré plus bas dans le fichier | accepté |
| deux `on Ping` dans le même agent | `DUPLICATE_HANDLER` |
| deux agents avec chacun un `on Ping` | accepté |
| `on Inconnu { }` | `UNKNOWN_SYMBOL` |
| garde `[1]` ; garde `[]` | `TYPE_MISMATCH` ; `SYNTAX_ERROR` |
| `on Initialize`, `on Destroy [true]` | inchangés |

`runtime/test_sarl_events.py` : tous les agents reçoivent l'événement, l'émetteur aussi ; un agent sans handler n'est pas
gêné ; un agent arrêté ne reçoit rien ; les événements arrivent dans l'ordre ; une boucle sans fin s'arrête avec une erreur.

## Questions possibles à l'oral

- Pourquoi une file, plutôt qu'appeler les handlers directement dans `emit` ?
- Que se passe-t-il si un agent fait `killMe` pendant la distribution d'un événement ?
- Pourquoi un seul handler par événement, alors que SARL en accepte plusieurs ?

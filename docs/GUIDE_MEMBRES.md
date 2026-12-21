# Guide des membres : qui a fait quoi (niveau 1)

Les listes de tâches du professeur parlaient de fichiers Python (`agent_parser.py`...). Le groupe a
décidé de tout faire en **Java 11**. Au lieu d'un fichier par tâche, **chaque fonctionnalité est une
tranche verticale** qui traverse les mêmes fichiers.

```text
                 Parser.java       Semantic.java     PythonGenerator.java    Runtime Python        Test
Membre 1 Agents    parseAgent        doublons          generateAgent           sarl_runtime.py       AgentTest
Membre 2 Spawn     parseUses         agent connu       generateSpawn           sarl_spawn.py         SpawnTest
                   parseSpawn
Membre 3 Init      parseInitialize   1 seul handler    generateInitialize      sarl_initialize.py    InitializeTest
Membre 4 Destroy   parseDestroy      1 seul handler    generateDestroy         sarl_destroy.py       DestroyTest
                   parseKillMe                         generateKillMe
```

**Le niveau 1 est terminé** : les quatre parties sont implémentées, `examples/Integration.sarl` se
transpile, et le Python généré s'exécute avec le runtime.

> Chaque membre a une fiche détaillée (ce qui est fait, les règles, les tests, les questions pour
> l'oral) : `docs/membres/README_MEMBRE_1.md` à `README_MEMBRE_4.md`. Ce guide est la vue d'ensemble.
> La suite (niveaux 2 + 3) est décrite dans `docs/membres/NIVEAU2_CONTRAT.md`.

## 1. Méthode de travail commune (à garder pour le niveau 2)

1. Lire `EXPLICATION.md`, `GRAMMAIRE.md`, puis `PARSER.md`, `ARBRE.md`, `SEMANTIC.md`, `GENERATEUR.md`.
2. Créer sa branche Git : `git checkout -b membre3-if-while` (adapter le nom).
3. Travailler **dans l'ordre** : (a) parser, (b) test du parser, (c) générateur, (d) sémantique.
4. Après chaque morceau : `mvn test`, ou le bouton vert d'IntelliJ à côté du test.
5. Ne modifier que ses méthodes (marquées `MEMBRE n` dans le code). `SyntaxTree.java` est partagé :
   prévenir le groupe avant de le modifier.
6. Écrire du **Java 11** : pas de `record`, pas de `instanceof Type nom`, pas de `switch` avec `->`,
   pas de `.toList()` sur un stream (utiliser `Collectors.toList()`).
7. Commentaire `// IA : ...` à chaque endroit où une IA a aidé. Comprendre chaque ligne poussée :
   chacun doit pouvoir expliquer tout le code.
8. `git add`, `git commit`, `git push`, puis une *pull request* relue par un autre membre.

## 2. Comment écrire un test

Un test transpile une petite chaîne SARL et regarde le résultat (modèle : `AgentTest`).

```java
@Test
void initializeHandlerGeneratesAMethod() {
    Transpiler.Result r = Transpiler.transpile("agent A { on Initialize { info(\"hi\") } }");
    assertTrue(r.success());
    assertTrue(r.python().contains("def on_initialize(self, occurrence):"));
}
```

`Transpiler.Result` offre : `success()`, `python()` (le texte, `null` s'il y a des erreurs),
`errors()` (la liste des diagnostics) et `has(Diagnostics.Code.X)`. Pour un cas d'erreur :

```java
Transpiler.Result r = Transpiler.transpile("agent A { on Initialize [x] { } }");
assertFalse(r.success());
assertTrue(r.has(Diagnostics.Code.UNSUPPORTED_FEATURE));
```

Le comportement à l'exécution (UUID, « une seule fois », état `STOPPED`...) se teste en Python, dans
`runtime/test_*.py` : `python -m unittest discover -s runtime`.

## 3. Récapitulatif par membre

| Membre | SARL | Python généré | Erreurs gérées |
|---|---|---|---|
| 1 | `agent A { }` | `class A(Agent):` (+ `pass`) | nom ou accolade manquant, membre non supporté, doublon |
| 2 | `uses Lifecycle`, `spawn(typeof(C), "Max", 20)` | rien ; `self.runtime.spawn(C, "Max", 20, spawner=self)` | capacité inconnue, spawn mal formé, forme non supportée, agent inconnu |
| 3 | `on Initialize { ... }` | `def on_initialize(self, occurrence):` | garde, deux handlers |
| 4 | `on Destroy [true] { ... }`, `killMe` | `def on_destroy(self, occurrence):` (+ `if True:`) ; `self.runtime.stop(self)` | garde vide ou non booléenne, `{` manquant, deux handlers |

## 4. Décisions prises par le groupe

1. **`class A(Agent):`** avec `from sarl_runtime import Agent` en tête du fichier généré.
2. **Tests** : le texte généré est testé en Java ; le comportement exécuté en Python dans `runtime/`.
   L'exécution n'est pas exigée par le professeur : le runtime est un bonus.
3. **Syntaxe de `spawn`** : seule la forme `spawn(typeof(Agent), arguments...)` est supportée.
4. **Garde de `on Destroy`** : extra du Membre 4, limitée à `[true]` et `[false]` au niveau 1.
5. **Java 11** pour tout le projet.
6. **`uses` facultatif** : comme dans les exemples, `info`, `spawn` et `killMe` ne demandent pas
   `uses Logging` / `uses Lifecycle` (simplification par rapport au vrai SARL).

## 5. Vérification finale du niveau 1

- [x] `mvn test` entièrement vert (42 tests Java au niveau 1, 55 avec la PR 0b)
- [x] `python -m unittest discover -s runtime` vert (21 tests Python)
- [x] `examples/InitDestroy.sarl`, `examples/Integration.sarl`, `examples/KillMe.sarl` se transpilent
- [x] le Python généré passe `ast.parse` et s'exécute avec le runtime
- [x] chaque cas non supporté donne une erreur avec ligne et colonne

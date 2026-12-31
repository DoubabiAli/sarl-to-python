# Niveau 4, Membre 1 (Hamza) : `event`, et reprise de `var` / `val` / `def`

**Ta mission** : faire reconnaître, vérifier et traduire la déclaration d'un événement, puis reprendre ton code
provisoire du niveau 2.

```sarl
event Hello
event Ping {
    val value : int
    val unit = "s"
}
```

doit devenir

```python
from sarl_runtime import Agent, Event


class Hello(Event):
    pass


class Ping(Event):
    def __init__(self, value):
        self.value = value
        self.unit = "s"
```

Temps estimé : 5 h. **Pull Request ouverte mardi 5 janvier au soir : ta partie est fusionnée en premier.**

**Lis d'abord `NIVEAU4_CONTRAT.md`** (sous-ensemble, nœuds, règles du Python). IA : fiche rédigée avec l'aide de Claude.

---

## Étape 0 : préparer ton poste (15 min)

Attends que le squelette du Membre 3 soit dans `main` (samedi midi). Si tu travailles sur ton fork, clique d'abord sur
**Sync fork** sur GitHub. Puis :

```bash
git checkout main
git pull
git checkout -b membre1-event
```

Dans IntelliJ, panneau Maven : `clean`, puis `test`. Tout doit être vert avant de commencer.

## Étape 1 : comprendre (30 min)

| Fichier | À comprendre |
|---|---|
| `Parser.java` : `parseAgent()`, `parseVarDecl()` | comment on lit un nom, une accolade, un champ |
| `Semantic.java` : `analyze()`, `declareVariable()` | dans quel ordre les noms sont déclarés |
| `PythonGenerator.java` : `generateConstructor()` | comment on écrit un `__init__` |

L'idée importante : en SARL, on n'écrit pas de constructeur. `new Ping(1)` marche parce que le langage en crée un à
partir des champs **sans valeur**. C'est donc à toi de l'écrire en Python.

## Étape 2 : le Parser (45 min)

```java
private SyntaxTree.EventDecl parseEvent() {
    Token keyword = advance();                                   // event
    Token name = expect(Tag.ID, Diagnostics.Code.MISSING_IDENTIFIER, "nom d'événement attendu");
    List<SyntaxTree.VarDecl> fields = new ArrayList<>();
    if (match(Tag.LBRACE)) {                                     // « event Hello » tout seul est permis
        while (!check(Tag.RBRACE) && !check(Tag.EOF)) {
            if (???) {                                           // ni var, ni val
                throw error(Diagnostics.Code.UNSUPPORTED_FEATURE, "un événement ne contient que des champs");
            }
            fields.add((SyntaxTree.VarDecl) ???);                // quelle méthode lit déjà un champ ?
        }
        expect(Tag.RBRACE, Diagnostics.Code.MISSING_BRACE, "'}' attendu pour fermer l'événement");
    }
    return new SyntaxTree.EventDecl(name.lexeme(), fields, keyword.line(), keyword.column());
}
```

Pourquoi tester `EOF` dans la boucle ? Sans cela, `event Ping {` jamais fermé ferait une boucle sans fin.

## Étape 3 : le Semantic (1 h)

`declareEvent(event)`, dans cet ordre :

1. `declareGlobal(event.name(), "event", event)` (dans le squelette). S'il renvoie `false`, le nom est déjà pris :
   l'erreur est signalée, arrête-toi là.
2. Ouvre une portée pour les champs : `global.openContext()`. Range-la aussi dans `agentMembers`.
3. Pour chaque champ :
   - le nom existe déjà dans cette portée (`getLocal`) : `DUPLICATE_DECLARATION` ;
   - **pas de valeur, mais un type** : `checkType`, puis déclare toi-même le symbole (`"field"`) ;
   - sinon : `declareVariable(champ, portée, "field")`, qui fait déjà tout le travail.
4. Remplis `events` et `eventFields` : les Membres 2 et 3 les lisent.

| Piège | Explication |
|---|---|
| `val value : int` sans valeur | `declareVariable` le refuse, car une variable `val` doit recevoir une valeur. Dans un événement, la valeur arrive par le constructeur : c'est le deuxième cas ci-dessus |
| `val x = this.y` | si `agentMembers` vaut encore `null`, Java lève une `NullPointerException` : d'où le point 2 |

## Étape 4 : le Générateur (45 min)

`generateEvent(event)` :

1. `class Nom(Event):` ;
2. aucun champ : `pass` ;
3. sinon `def __init__(self` + un paramètre par champ **sans valeur**, dans l'ordre + `):` ;
4. une ligne par champ : `self.value = value`, ou `self.unit = "s"` si le champ a une valeur.

Utilise `pyName(...)` partout, pour le champ **et** pour le paramètre : `val from : int` donne `self.from_ = from_`.

## Étape 5 : reprendre ton code du niveau 2 (1 h 30)

Les sections `MEMBRE 1 (PROVISOIRE)` de `Parser`, `Semantic` et `PythonGenerator` ont été écrites par le Membre 3 avec
une IA. **Tu devras les expliquer à l'oral.**

1. Lis chaque méthode et simplifie ce que tu veux. Les tests doivent rester verts.
2. Remplace `(PROVISOIRE)` et « à remplacer par la PR du Membre 1 » par ta relecture. Garde le commentaire `// IA :`.
3. **Adapte `resolveName`.** Elle refuse seulement les genres `"agent"` et `"method"`. Avec le niveau 4, `info(Ping)`
   serait donc accepté, alors qu'un événement n'est pas une valeur. N'accepte plus que `"field"`, `"local"` et `"param"` ;
   sinon `UNKNOWN_SYMBOL`. Ajoute un test.
4. Relis `docs/TABLE_LL1.md`, surtout le §10 (le cas de `return`).

## Étape 6 : les tests, `EventTest.java` (45 min)

| Test | SARL | Ce qu'on vérifie |
|---|---|---|
| événement vide | `event Hello` puis `event Hello { }` | `class Hello(Event):` et `pass` |
| un champ | `event Ping { val value : int }` | le Python du haut de cette fiche |
| mélange | `event P { val a : int val u = "s" var b : String }` | `def __init__(self, a, b):` |
| nom réservé | `event P { val from : int }` | `self.from_ = from_` |
| sans événement | `agent A { }` | `from sarl_runtime import Agent`, inchangé |
| nom pris | deux `event A` ; `event A` et `agent A { }` ; `event Agent` | `DUPLICATE_DECLARATION` |
| champ en double | `event A { val x : int val x : int }` | `DUPLICATE_DECLARATION` |
| champ sans type ni valeur | `event A { val x }` | `UNSUPPORTED_FEATURE` |
| constructeur ou méthode | `event A { new(x : int) { } }` ; `event A { def f() { } }` | `UNSUPPORTED_FEATURE` |
| héritage | `event B extends A` | `UNSUPPORTED_FEATURE` |
| nom manquant | `event { }` | `MISSING_IDENTIFIER` |

**Un ancien test va échouer, c'est normal** : `AgentTest.unsupportedTopLevelDeclarationIsReported` vérifie que
`event Ping` est refusé. Remplace `event Ping` par `behavior B { }`, qui reste hors du sous-ensemble.

## Étape 7 : documentation et envoi (30 min)

Ajoute tes lignes dans `GRAMMAIRE.md`, `ARBRE.md`, `GENERATEUR.md` et `NIVEAU2_LIMITES.md`, puis :

```bash
git add .
git commit -m "Membre 1 niveau 4 : evenements, reprise de var, val et def"
git push -u origin membre1-event
```

Ouvre la Pull Request vers `main`. Le Membre 4 la relit ; toi, tu relis celle du Membre 2.

## Checklist de fin

- [ ] `parseEvent`, `declareEvent`, `generateEvent` écrits
- [ ] `events` et `eventFields` remplis
- [ ] plus aucun `(PROVISOIRE)` dans le code ; `info(Ping)` refusé
- [ ] `EventTest` vert, et tout `mvn clean test` aussi
- [ ] commentaires `// IA :` présents
- [ ] je sais expliquer chaque ligne

## Questions pour l'oral

1. Pourquoi les événements sont-ils déclarés **avant** de vérifier les agents ?
2. D'où vient le constructeur Python, alors que le SARL n'en écrit pas ?
3. Pourquoi un `val` sans valeur est-il refusé dans une méthode, mais accepté dans un événement ?
4. Quelle différence entre un champ, un paramètre et une variable locale dans la table des symboles ?
5. Pourquoi les champs d'un agent sont-ils dans `__init__`, et pas au niveau de la classe ?
6. Quel est le seul cas non LL(1) de la grammaire, et comment est-il résolu ?

## Si tu es bloqué

- Affiche les erreurs : `System.out.println(Transpiler.transpile("event Ping").errors());`
- `ClassCastException` : tu as fait `add(parseVarDecl())` sans `(SyntaxTree.VarDecl)`.
- Préviens le groupe **mardi au plus tard**, pas mercredi.

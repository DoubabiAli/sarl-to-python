# Niveau 4, Membre 2 (Nour) : `emit`, `occurrence.champ` et l'exemple commun

**Ta mission** : permettre à un agent d'envoyer un événement et de lire les données de celui qu'il reçoit.

```sarl
on Pong {
    emit(new Ping(occurrence.value + 1))
}
```

doit devenir

```python
def on_Pong(self, occurrence):
    self.runtime.emit(Ping(occurrence.value + 1))
```

Temps estimé : 5 h. **Pull Request ouverte mardi 5 janvier au soir.** Fusion après les Membres 1 et 3.

**Lis d'abord `NIVEAU4_CONTRAT.md`** (sous-ensemble, nœuds, règles du Python). IA : fiche rédigée avec l'aide de Claude.

---

## Étape 0 : préparer ton poste (15 min)

Attends que le squelette du Membre 3 soit dans `main` (samedi midi), puis :

```bash
git checkout main
git pull
git checkout -b membre2-emit
```

Dans IntelliJ, panneau Maven : `clean`, puis `test`. Tout doit être vert avant de commencer.

## Étape 1 : relire tes expressions du niveau 2 (1 h)

Tes appels, `return` et le calcul des types ont été complétés avec une IA. **Tu devras les expliquer à l'oral.** Lis les
sections `MEMBRE 2` de `Parser`, `Semantic` et `PythonGenerator`, puis réponds à voix haute :

- Pourquoi `1 + 2 * 3` donne-t-il `1 + (2 * 3)` ?
- Que fait `checkCall`, ligne par ligne ? (Tu vas réutiliser la même idée.)
- Pourquoi `typeOf` renvoie-t-il parfois `null` ?

## Étape 2 : le Parser (45 min)

```java
private SyntaxTree.Statement parseEmit() {
    Token keyword = advance();                                   // emit
    expect(Tag.LPAREN, Diagnostics.Code.SYNTAX_ERROR, "'(' attendu après 'emit'");
    SyntaxTree.Expression value = ???;                           // la méthode qui lit une valeur
    if (!(value instanceof SyntaxTree.NewObject)) {
        diag.report(Diagnostics.Code.UNSUPPORTED_FEATURE, value.line(), value.column(),
                "écrire emit(new Evenement(...))");
        throw new SyntaxError();
    }
    if (check(Tag.COMMA)) {                                      // emit(evenement, filtre) existe en SARL
        throw error(Diagnostics.Code.UNSUPPORTED_FEATURE, "emit avec un filtre n'est pas supporté");
    }
    ???                                                          // fermer la parenthèse, ';' facultatif
    return new SyntaxTree.EmitStatement((SyntaxTree.NewObject) value, keyword.line(), keyword.column());
}
```

`parseOccurrence()` : lis `occurrence`, puis exige `.` (sinon `UNSUPPORTED_FEATURE`), puis un nom. Renvoie un
`OccurrenceField(nom)`. Regarde comment `parsePrimary()` lit `this.x` : c'est presque pareil.

Dans `checkCapacity`, accepte aussi `DefaultContextInteractions`. Le Membre 4 déplace ensuite cette vérification : en cas
de conflit à la fusion, c'est **sa** version qu'on garde.

## Étape 3 : le Semantic (1 h)

`checkEmit(statement, scope)` :

1. Calcule le type de **chaque** argument avec `typeOf`, et vérifie-le avec `requireValue`. Fais-le en premier, même si
   l'événement n'existe pas : ainsi toutes les erreurs sont signalées.
2. Cherche l'événement dans `events`. Absent : `UNKNOWN_SYMBOL`.
3. Fais la liste des champs **sans valeur** (`field.init() == null`) : ce sont les paramètres attendus.
4. Compare le nombre (`WRONG_ARGUMENT_COUNT`), puis chaque type avec `Types.isAssignable` (`TYPE_MISMATCH`).

`typeOfOccurrenceField(node)` :

```java
if (currentEvent == null) { ??? }                                // hors d'un handler : UNSUPPORTED_FEATURE
SymbolTable.Symbol field = eventFields.get(currentEvent.name()).getLocal(node.name());
if (field == null) { ??? }                                       // champ inconnu : UNKNOWN_SYMBOL
return ???;
```

**Attention à `spawn`** : les événements sont maintenant dans la même table que les agents. Dans `checkSpawn`, vérifie
que le genre du nom est bien `"agent"`. Sinon `spawn(typeof(Ping))` serait accepté.

## Étape 4 : le Générateur (30 min)

- `generateEmit` : `self.runtime.emit(` + nom + `(` + arguments + `))`. `joinExpressions(...)` écrit déjà les arguments.
- `generateOccurrenceField` : `"occurrence." + pyName(nom)`. Sans `pyName`, un champ `from` donnerait du Python invalide.

## Étape 5 : les tests, `EmitTest.java` (45 min)

Dans tous les tests, commence par `event Hello event Ping { val value : int }`. **Il te faut donc le code du
Membre 1.** Dès que sa branche est sur GitHub : `git fetch`, puis `git merge origin/membre1-event`. Même chose avec
`origin/membre3-event-handler` pour les tests avec `on Ping`. Avant cela, teste le Parser et les cas d'erreur.

| Test | SARL (dans `on Initialize`, sauf indication) | Ce qu'on vérifie |
|---|---|---|
| sans champ | `emit(new Hello())` | `self.runtime.emit(Hello())` |
| avec champ | `emit(new Ping(1))` | `self.runtime.emit(Ping(1))` |
| dans un `if` ; dans un `def` | `if (true) { emit(new Hello()) }` | la bonne indentation |
| lire un champ | `on Ping { if (occurrence.value > 1) { } }` | `if occurrence.value > 1:` |
| événement inconnu | `emit(new Zut())` | `UNKNOWN_SYMBOL` |
| nombre d'arguments | `emit(new Ping())` | `WRONG_ARGUMENT_COUNT` |
| type | `emit(new Ping("a"))` | `TYPE_MISMATCH` |
| autre chose que `new` | `emit(1)` | `UNSUPPORTED_FEATURE` |
| filtre | `emit(new Hello(), 1)` | `UNSUPPORTED_FEATURE` |
| champ inconnu | `on Ping { info(occurrence.zzz) }` | `UNKNOWN_SYMBOL` |
| hors d'un handler | `info(occurrence.value)` | `UNSUPPORTED_FEATURE` |
| `occurrence` seul | `var x = occurrence` | `UNSUPPORTED_FEATURE` |
| parenthèse oubliée | `emit(new Ping(1)` | `SYNTAX_ERROR` |
| `spawn` d'un événement | `spawn(typeof(Ping))` | `UNKNOWN_AGENT_TYPE` |

## Étape 6 : envoyer (15 min)

Ajoute tes lignes dans `GRAMMAIRE.md`, `ARBRE.md`, `GENERATEUR.md` et `NIVEAU2_LIMITES.md`, puis :

```bash
git add .
git commit -m "Membre 2 niveau 4 : emit et occurrence"
git push -u origin membre2-emit
```

Ouvre la Pull Request vers `main`. Le Membre 1 la relit ; toi, tu relis celle du Membre 3.

## Étape 7 : l'exemple commun et la grammaire (1 h, jeudi 7, quand tout est fusionné)

1. Crée `examples/PingPong.sarl` avec le SARL du contrat, §7.
2. Ajoute un test qui le transpile et compare avec le Python du contrat.
3. Vérifie que `GRAMMAIRE.md` contient les règles des quatre membres.
4. Dans `TABLE_LL1.md`, ajoute les FIRST des nouvelles règles. Chacune commence par un mot réservé différent : il n'y a pas
   de nouveau conflit.

## Checklist de fin

- [ ] `parseEmit`, `parseOccurrence`, `checkEmit`, `typeOfOccurrenceField`, `generateEmit`, `generateOccurrenceField` écrits
- [ ] `spawn(typeof(Ping))` refusé
- [ ] `EmitTest` vert, et tout `mvn clean test` aussi
- [ ] `PingPong.sarl` se transpile comme dans le contrat
- [ ] commentaires `// IA :` présents
- [ ] je sais expliquer chaque ligne, y compris celles du niveau 2

## Questions pour l'oral

1. Comment sait-on que `occurrence.value` est un `int` ?
2. Que se passe-t-il, du Lexer au Python, pour `emit(new Ping(1 + 2))` ?
3. Pourquoi `occurrence.value` est-il refusé dans `on Initialize` ?
4. Comment les priorités des opérateurs sont-elles gérées dans le Parser ?
5. Pourquoi `7 / 2` devient-il `int(7 / 2)` ?
6. Qui reçoit un événement émis ? L'agent qui l'émet aussi ?

## Si tu es bloquée

- Affiche les erreurs : `System.out.println(Transpiler.transpile("...").errors());`
- `UNKNOWN_SYMBOL` sur un événement pourtant déclaré : le code du Membre 1 n'est pas encore dans ta branche.
- Préviens le groupe **mardi au plus tard**, pas mercredi.

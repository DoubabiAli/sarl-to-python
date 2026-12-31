# Niveau 4, Membre 3 (Ali) : squelette commun, `on Ping [garde]` et runtime

**Ta mission** : écrire le squelette dont tout le monde a besoin, puis faire réagir un agent à un événement.

```sarl
on Ping [occurrence.value > 3] {
    info("grand")
}
```

doit devenir

```python
def on_Ping(self, occurrence):
    if occurrence.value > 3:
        self.info("grand")
```

Temps estimé : 6 h, dont 2 h pour le squelette. **Le squelette doit être dans `main` samedi 2 janvier avant midi.**
Pull Request de ta mission : mardi 5 au soir.

**Lis d'abord `NIVEAU4_CONTRAT.md`** (sous-ensemble, nœuds, règles du Python). IA : fiche rédigée avec l'aide de Claude.

---

## Partie A : le squelette (2 h)

```bash
git checkout main
git pull
git checkout -b niveau4-squelette
```

| # | Fichier | À faire |
|---|---|---|
| 1 | `Tag.java` | `EVENT, EMIT, OCCURRENCE, CAPACITY, SKILL, IMPLEMENTS, SETSKILL` |
| 2 | `Lexer.java` | les 7 mots dans `KEYWORDS` |
| 3 | `Diagnostics.java` | `MISSING_IMPLEMENTATION` |
| 4 | `SyntaxTree.java` | les 7 nœuds du contrat, §4 ; trois listes de plus dans `ProgramNode` |
| 5 | `Parser.java` | aiguillages, synchronisation, méthodes `notImplemented` |
| 6 | `Semantic.java` | attributs partagés, `declareGlobal`, ordre des passes, méthodes vides |
| 7 | `PythonGenerator.java` | aiguillages, ligne `import`, méthodes vides |

**Point 4.** Garde les anciens constructeurs de `ProgramNode` : ils appellent le nouveau avec des listes vides. Sinon les
tests ne compilent plus.

**Point 5.** Dans `parse()`, la boucle accepte quatre mots au lieu d'un. Mets-les aussi dans les **trois** appels à
`synchronize(... Tag.AGENT)` de cette méthode. Dans `parseMember()`, après `on`, un `ID` mène à `parseEventHandler(on)`.
Dans `parseBlock()`, ajoute `EMIT` et `SETSKILL` à la synchronisation. Exemple de méthode vide :

```java
private SyntaxTree.EventDecl parseEvent() {
    throw notImplemented("Membre 1", "event");
}
```

**Point 6.** Tous les noms du fichier passent par une seule méthode, agents compris :

```java
/** Déclare un agent, un événement, une capacité ou un skill ; false si le nom est déjà pris. */
private boolean declareGlobal(String name, String kind, SyntaxTree.Node node) {
    if (global.getLocal(name) != null || name.equals("Agent") || name.equals("Event") || name.equals("Skill")) {
        diag.report(Diagnostics.Code.DUPLICATE_DECLARATION, node.line(), node.column(),
                "le nom " + name + " est déjà pris");
        return false;
    }
    global.declare(name, new SymbolTable.Symbol(name, kind, node.line(), node.column()));
    return true;
}
```

Ordre dans `analyze()` : imports, agents, événements, capacités, skills, puis le contenu des skills et des agents.

**Point 7.** `Agent`, plus `, Event` s'il y a un événement, plus `, Skill` s'il y a un skill.

**Vérifie avant de fusionner** :

- [ ] `mvn clean test` : les 131 tests passent toujours
- [ ] `event Ping`, `capacity C { }`, `skill S implements C { }` : erreur `UNSUPPORTED_FEATURE`, sans exception Java
- [ ] même chose pour `emit(1)` et `setSkill(1)` dans un `on Initialize`, et pour `on Ping { }` dans un agent

Pousse, ouvre la Pull Request, fusionne, puis **préviens les trois autres**.

## Partie B : `on Ping [garde] { ... }` (2 h)

```bash
git checkout main
git pull
git checkout -b membre3-event-handler
```

**Parser**

```java
private SyntaxTree.Node parseEventHandler(Token on) {
    Token name = advance();                                      // le nom de l'événement
    SyntaxTree.Expression guard = null;
    if (match(Tag.LBRACKET)) {
        guard = ???;                                             // n'importe quelle expression
        expect(Tag.RBRACKET, Diagnostics.Code.SYNTAX_ERROR, "']' attendu après la garde");
    }
    List<SyntaxTree.Statement> body = ???;
    return new SyntaxTree.EventHandler(name.lexeme(), guard, body, on.line(), on.column());
}
```

**Semantic**

- `checkEventHandlers(agent)`, appelée une fois par agent, après `declareMembers` : deux `on Ping` donnent
  `DUPLICATE_HANDLER`. Une méthode `def on_Ping()` en plus du handler donne `DUPLICATE_DECLARATION`, car les deux auraient
  le même nom en Python. Inspire-toi de `checkInitialize`.
- `checkEventHandler(handler, agentScope)`, appelée dans la passe B :

```java
currentEvent = events.get(handler.eventName());
if (currentEvent == null) { ??? return; }                        // UNKNOWN_SYMBOL
if (handler.guard() != null) checkCondition(handler.guard(), "handler", agentScope);
checkBlock(handler.body(), agentScope);
currentEvent = ???;                                              // sinon occurrence.x serait accepté ailleurs
```

**Générateur** : `def on_` + nom + `(self, occurrence):`, puis le corps avec `generateBlock`. Avec une garde, le corps
passe sous `if ...:`. Regarde `generateDestroy` : c'est la même forme.

Sans le Membre 2, teste avec les gardes `[true]` et `[1 < 2]`. Pour les événements, il te faut le code du Membre 1 : dès
que sa branche est sur GitHub, `git fetch` puis `git merge origin/membre1-event`.

## Partie C : le runtime (1 h 15)

L'exécution n'est pas exigée, mais elle permet une vraie démonstration.

| Fichier | À écrire |
|---|---|
| `sarl_runtime.py` | `class Event:` (vide) |
| `sarl_events.py` (nouveau) | `dispatch(runtime, event)`, ci-dessous |
| `sarl_spawn.py` | `self.events = []` dans `__init__` ; `emit(event)` l'ajoute à la file ; `run(max_events=1000)` la vide |
| `run.py` | `runtime.run()` après le premier `spawn`, avant d'arrêter les agents |

```python
def dispatch(runtime, event):
    """Donne l'événement à chaque agent vivant qui a un handler pour lui."""
    for agent in list(runtime.agents):                 # copie : un handler peut faire spawn ou killMe
        handler = getattr(agent, "on_" + type(event).__name__, None)
        if handler is not None and agent.state == AgentState.RUNNING:
            handler(event)
```

`run` retire le premier événement de la file, appelle `dispatch`, et recommence tant que la file n'est pas vide. Au-delà
de `max_events`, elle lève une erreur claire : deux agents peuvent se répondre sans fin.

## Étape finale : tests et envoi (45 min)

`EventHandlerTest.java`. Commence chaque test par `event Ping { val value : int }` :

| Test | SARL | Ce qu'on vérifie |
|---|---|---|
| sans garde, corps vide | `on Ping { }` | `def on_Ping(self, occurrence):` et `pass` |
| avec garde | `on Ping [1 < 2] { info("a") }` | `if 1 < 2:` et le corps indenté |
| déclaré plus bas | l'agent d'abord, `event Ping` ensuite | accepté |
| deux agents | chacun un `on Ping` | accepté |
| deux handlers | deux `on Ping` dans un agent | `DUPLICATE_HANDLER` |
| nom pris | `on Ping { } def on_Ping() { }` | `DUPLICATE_DECLARATION` |
| événement inconnu | `on Zut { }` | `UNKNOWN_SYMBOL` |
| garde non booléenne ; vide | `on Ping [1] { }` ; `on Ping [] { }` | `TYPE_MISMATCH` ; `SYNTAX_ERROR` |

`runtime/test_sarl_events.py` : l'émetteur reçoit aussi l'événement ; un agent sans handler n'est pas gêné ; un agent
arrêté ne reçoit rien ; l'ordre est respecté ; une boucle sans fin s'arrête avec une erreur.

**Un ancien test va échouer, c'est normal** : `AgentTest.unsupportedMemberIsReportedNotDropped` attend
`UNSUPPORTED_FEATURE` pour `on MonEvent { }`. C'est maintenant `UNKNOWN_SYMBOL`. Remplace dans ce test `on MonEvent { }`
par `behavior`, qui reste un membre non supporté.

Ajoute tes lignes dans `GRAMMAIRE.md`, `ARBRE.md`, `GENERATEUR.md` et `NIVEAU2_LIMITES.md`, puis :

```bash
git add .
git commit -m "Membre 3 niveau 4 : handlers d'evenements et runtime"
git push -u origin membre3-event-handler
```

Ouvre la Pull Request vers `main`. Le Membre 2 la relit ; toi, tu relis celle du Membre 4.

## Checklist de fin

- [ ] squelette fusionné samedi avant midi, groupe prévenu
- [ ] `parseEventHandler`, `checkEventHandlers`, `checkEventHandler`, `generateEventHandler` écrits
- [ ] `currentEvent` remis à `null` après chaque handler
- [ ] tests Java et Python verts
- [ ] commentaires `// IA :` présents
- [ ] je sais expliquer chaque ligne

## Questions pour l'oral

1. Pourquoi une file d'événements, plutôt qu'appeler les handlers directement dans `emit` ?
2. Que se passe-t-il si un agent fait `killMe` pendant la distribution d'un événement ?
3. Pourquoi un seul handler par événement, alors que SARL en accepte plusieurs ?
4. Pourquoi `on Initialize` et `on Ping` commencent-ils pareil sans poser de problème au Parser ?
5. À quoi sert `currentEvent` ?
6. Pourquoi `new HashSet<Integer>()` donne-t-il `set()` et pas `{}` ?

## Si tu es bloqué

- Affiche les erreurs : `System.out.println(Transpiler.transpile("...").errors());`
- Un ancien test ne compile plus après le squelette : tu as supprimé un ancien constructeur de `ProgramNode`.
- Le squelette prend du retard : préviens le groupe **vendredi soir**, car il bloque tout le monde.

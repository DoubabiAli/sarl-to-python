# Le Parser (analyse syntaxique)

Fichier de code : `src/main/java/Parser.java`. Méthodes classiques : descente récursive
et récupération d'erreurs en mode panique.

## 1. À quoi sert le Parser

Le Lexer a donné une liste de tokens. Le Parser :
1. vérifie que les tokens respectent la grammaire (`GRAMMAIRE.md`) ;
2. **construit l'arbre syntaxique** (`SyntaxTree.java`, voir `ARBRE.md`) ;
3. signale les erreurs avec leur position.

Il ne génère **jamais** de Python. Il ne regarde que des tokens.

## 2. Descente récursive : une méthode par règle

Pour chaque non-terminal de la grammaire il y a une méthode. La méthode lit ses tokens, et
**retourne le nœud de l'arbre** correspondant. Quand une règle en contient une autre, la méthode
appelle l'autre méthode.

```text
parse()                         <programme>
  parseImport()                 import java.util.List                 (Membre 4)
  parseAgent()                  <agent>
    parseMember()               <membre>
      parseUses()               uses ...                              (Membre 2)
      parseInitialize()         on Initialize { ... }                 (Membre 3)
      parseDestroy()            on Destroy [garde] { ... }            (Membre 4)
      parseVarDecl()            champ var / val                       (Membre 1)
      parseMethod()             def f(a : int) : int { ... }          (Membre 1)
        parseType()             int, List<Integer>
        parseBlock()            { instructions }
          parseStatement()      <instruction>
            parseInfo()         info(...)
            parseSpawn()        spawn(...)                            (Membre 2)
            parseKillMe()       killMe                                (Membre 4)
            parseVarDecl()      variable locale                       (Membre 1)
            parseIf()           if / else if / else                   (Membre 3)
            parseWhile()        while                                 (Membre 3)
            parseReturn()       return                                (Membre 2)
            parseIdStatement()  x = 1, f(1), liste.add(1)             (Membre 2)
              parseAssignRest() ce qui suit le =                      (Membre 1)
```

Les expressions ont une méthode par niveau de priorité (Membre 2), de la plus faible à la plus forte :

```text
parseExpression()  ||
  parseAnd()  &&
    parseEquality()  ==  !=
      parseComparison()  <  >  <=  >=
        parseAdditive()  +  -
          parseMultiplicative()  *  /
            parseUnary()  !  -
              parsePostfix()  .methode(...)
                parsePrimary()  valeur, nom, appel, ( ... ), this.x
                  parseCollectionLiteral()  #[...]  #{...}            (Membre 3)
                    parseMapRest()          #{cle -> valeur}          (Membre 4)
                  parseNew()                new ArrayList<T>()        (Membre 3)
```

Exemple avec `1 + 2 * 3` : `parseAdditive()` demande sa partie droite à `parseMultiplicative()`, qui lit `2 * 3` en
entier. L'arbre est donc `1 + (2 * 3)` : les priorités viennent de l'ordre des appels.

## 3. Les outils de lecture (déjà écrits)

| Méthode | Ce qu'elle fait |
|---|---|
| `peek()` | regarde le token courant **sans avancer** |
| `advance()` | retourne le token courant et avance d'un token (jamais au-delà de `EOF`) |
| `check(tag)` | `true` si le token courant a ce type |
| `match(tag)` | si le token courant a ce type : avance et retourne `true`, sinon `false` |
| `expect(tag, code, message)` | comme `match`, mais si ce n'est pas le bon token : **signale une erreur et sort de la méthode** |
| `error(code, message)` | écrit l'erreur dans `Diagnostics` (avec ligne et colonne du token courant), retourne une exception à lancer : `throw error(...)` |

Quand on **doit** avoir un certain token, on utilise `expect`. Quand il est **facultatif**, on
utilise `match` (exemple : le `;` après `info(...)`).

## 4. Un exemple complet : `parseInfo()`

```java
private SyntaxTree.Statement parseInfo() {
    Token keyword = advance();                                              // info
    expect(Tag.LPAREN, Diagnostics.Code.SYNTAX_ERROR, "'(' attendu après 'info'");
    SyntaxTree.Expression message = parseExpression();                      // la valeur
    expect(Tag.RPAREN, Diagnostics.Code.SYNTAX_ERROR, "')' attendu");
    match(Tag.SEMICOLON);                                                   // ';' facultatif
    return new SyntaxTree.InfoStatement(message, keyword.line(), keyword.column());
}
```

C'est la forme de **toutes** les méthodes du Parser :
1. garder le token de départ (pour la position dans l'arbre) ;
2. lire le reste avec `expect` / `match` / les autres méthodes `parseXxx` ;
3. retourner le nœud de l'arbre.

## 5. Les erreurs : mode panique

Quand `expect` ou `error` échoue, la méthode **sort immédiatement** (une exception interne
`SyntaxError`, sans message : l'erreur est **déjà** dans `Diagnostics`). La méthode appelante
l'attrape, puis appelle `synchronize(...)` : elle **jette les tokens** jusqu'à un token « sûr »
(un token qui peut commencer l'élément suivant, ou fermer l'élément courant). L'analyse continue
ensuite, ce qui permet de trouver **plusieurs erreurs** en un seul passage.

| Zone | Tokens de synchronisation | Où dans le code |
|---|---|---|
| imports | `import`, `agent` | `parse()` |
| fichier | `agent` (et fin de fichier) | `parse()` |
| membres d'un agent | `uses`, `on`, `var`, `val`, `def`, `}` | `parseAgent()` |
| instructions d'un bloc | `info`, `spawn`, `killMe`, `var`, `val`, `if`, `while`, `return`, identifiant, `this`, `}` | `parseBlock()` |

Ces ensembles sont `FIRST ∪ FOLLOW` de la règle (voir `TABLE_LL1.md`). `synchronize` saute un bloc
`{ ... }` d'un seul coup, pour ne pas s'arrêter sur une accolade fermante qui ne nous concerne pas.

Le motif `int start = pos; ... if (pos == start) advance();` dans les boucles empêche une **boucle
infinie** : si une erreur n'a consommé aucun token, on en saute un de force.

## 6. Les méthodes, une par une

### Niveau 1

| Méthode | Token courant en entrant | Retourne | Erreurs |
|---|---|---|---|
| `parseUses()` | `uses` | un `UsesNode` | nom manquant : `SYNTAX_ERROR` ; capacité autre que `Lifecycle` / `Logging` : `UNSUPPORTED_FEATURE` (`checkCapacity`) |
| `parseSpawn()` | `spawn` | un `SpawnStatement` | parenthèse, `typeof` ou nom manquant : `MALFORMED_SPAWN` |
| `parseInitialize(on)` | `Initialize` (le `on` est déjà consommé et donné en paramètre) | un `InitializeNode` | garde `[...]` : `UNSUPPORTED_FEATURE` |
| `parseDestroy(on)` | `Destroy` (idem) | un `DestroyNode` (avec la garde ou `null`) | garde vide ou `]` manquant : `SYNTAX_ERROR` ; garde autre que `true`/`false` : `UNSUPPORTED_FEATURE` ; `{` manquant : `MISSING_BRACE` |
| `parseKillMe()` | `killMe` | un `KillMeStatement` | |

### Niveau 2

| Méthode | Token courant en entrant | Retourne | Erreurs |
|---|---|---|---|
| `parseImport()` | `import` | un `ImportDecl` | nom manquant : `SYNTAX_ERROR` |
| `parseVarDecl()` | `var` ou `val` | un `VarDecl` | nom manquant : `MISSING_IDENTIFIER` |
| `parseMethod()` | `def` | un `MethodDecl` | paramètre sans type : `SYNTAX_ERROR` ; `def f<T>` : `UNSUPPORTED_FEATURE` |
| `parseIf()`, `parseWhile()` | `if`, `while` | un `IfStatement`, un `WhileStatement` | pas d'accolade : `MISSING_BRACE` |
| `parseReturn()` | `return` | un `ReturnStatement` | |
| `parseIdStatement()` | un nom ou `this` | un `Assign` ou un `ExprStatement` | `x` ou `x + 1` tout seul : `SYNTAX_ERROR` ; `x += 1`, `x++` : `UNSUPPORTED_FEATURE` |
| `parseExpression()` | début d'une valeur | une `Expression` | rien de lisible : `SYNTAX_ERROR` ; `null`, lambda, `===`, `**` : `UNSUPPORTED_FEATURE` |
| `parseCollectionLiteral()` | `#` | `ListLiteral`, `SetLiteral` ou `MapLiteral` | littéral vide : `UNSUPPORTED_FEATURE` |
| `parseNew()` | `new` | un `NewObject` | |

La méthode `notImplemented(...)` reste disponible pour les squelettes de l'étape suivante.

## 7. Règles de conduite

- Une méthode du Parser ne touche **pas** à Python et ne regarde pas l'arbre des autres : elle lit
  des tokens et retourne un nœud.
- Ne modifiez que vos propres méthodes (`MEMBRE n`), pour éviter les conflits Git.
- Si vous ajoutez une règle, mettez à jour `GRAMMAIRE.md` et `TABLE_LL1.md`.

# Table d'analyse LL(1) : FIRST, FOLLOW et predictive parsing

Méthode classique de l'analyse syntaxique prédictive : grammaire numérotée `⟨X⟩ ::= ...`, fonctions FIRST et FOLLOW, table d'analyse
`M[X, a]` avec des numéros de règles, et *nonrecursive predictive parsing* avec les colonnes
**stack / input / output**.

> Le `Parser.java` du projet est une **descente récursive** (une méthode par non-terminal), pas un analyseur à table. Mais les deux méthodes reposent sur la même idée : la table
> dit quelle règle choisir en regardant **un seul token** (le lookahead). Voir le paragraphe 06 pour
> le lien entre chaque ligne de la table et chaque méthode du Parser.

# Partie 1 : la grammaire du niveau 1

Petite grammaire d'entraînement. La grammaire complète (avec le niveau 2) est dans la partie 2, à partir du
paragraphe 07.

## 00 | La grammaire

Les non-terminaux sont écrits `⟨X⟩`. Les terminaux sont les tokens : `agent`, `uses`, `on`,
`Initialize`, `Destroy`, `[`, `]`, `true`, `false`, `info`, `spawn`, `typeof`, `killMe`, `id`, `chaine`,
`nombre`, `{`, `}`, `(`, `)`, `,`. Le symbole `$` est la fin de fichier (`eof` dans certains livres).
`ϵ` est la chaîne vide. Le symbole de départ est `⟨programme⟩`.

```text
(1)   ⟨programme⟩     ::= ⟨agent⟩ ⟨programme⟩
(2)   ⟨programme⟩     ::= ϵ
(3)   ⟨agent⟩         ::= agent id { ⟨membres⟩ }
(4)   ⟨membres⟩       ::= ⟨membre⟩ ⟨membres⟩
(5)   ⟨membres⟩       ::= ϵ
(6)   ⟨membre⟩        ::= uses id ⟨identifiants⟩
(7)   ⟨membre⟩        ::= on ⟨handler⟩
(8)   ⟨identifiants⟩  ::= , id ⟨identifiants⟩
(9)   ⟨identifiants⟩  ::= ϵ
(10)  ⟨handler⟩       ::= Initialize ⟨bloc⟩
(11)  ⟨handler⟩       ::= Destroy ⟨garde⟩ ⟨bloc⟩
(12)  ⟨garde⟩         ::= [ ⟨booleen⟩ ]
(13)  ⟨garde⟩         ::= ϵ
(14)  ⟨booleen⟩       ::= true
(15)  ⟨booleen⟩       ::= false
(16)  ⟨bloc⟩          ::= { ⟨instructions⟩ }
(17)  ⟨instructions⟩  ::= ⟨instruction⟩ ⟨instructions⟩
(18)  ⟨instructions⟩  ::= ϵ
(19)  ⟨instruction⟩   ::= info ( ⟨expression⟩ )
(20)  ⟨instruction⟩   ::= spawn ( typeof ( id ) ⟨arguments⟩ )
(21)  ⟨instruction⟩   ::= killMe
(22)  ⟨arguments⟩     ::= , ⟨expression⟩ ⟨arguments⟩
(23)  ⟨arguments⟩     ::= ϵ
(24)  ⟨expression⟩    ::= chaine
(25)  ⟨expression⟩    ::= nombre
(26)  ⟨expression⟩    ::= id
(27)  ⟨expression⟩    ::= ⟨booleen⟩
```

Le `;` facultatif (après `uses ...`, `info(...)`, `spawn(...)`, `killMe`) n'est pas dans la grammaire :
le Parser l'accepte avec `match(Tag.SEMICOLON)`.

Toutes ces constructions sont dans `Parser.java`, qui accepte maintenant davantage : voir la partie 2.

## 01 | Les fonctions FIRST et FOLLOW

- `FIRST(α)` : l'ensemble des terminaux par lesquels peut **commencer** une chaîne dérivée de `α`.
  Si `α` peut dériver `ϵ`, alors `ϵ ∈ FIRST(α)`.
- `FOLLOW(A)` : l'ensemble des terminaux qui peuvent apparaître **juste après** `A` dans une
  dérivation. `$ ∈ FOLLOW(S)` pour le symbole de départ `S`.

| Non-terminal | FIRST | FOLLOW |
|---|---|---|
| `⟨programme⟩` | `agent`, `ϵ` | `$` |
| `⟨agent⟩` | `agent` | `agent`, `$` |
| `⟨membres⟩` | `on`, `uses`, `ϵ` | `}` |
| `⟨membre⟩` | `on`, `uses` | `on`, `uses`, `}` |
| `⟨identifiants⟩` | `,`, `ϵ` | `on`, `uses`, `}` |
| `⟨handler⟩` | `Destroy`, `Initialize` | `on`, `uses`, `}` |
| `⟨garde⟩` | `[`, `ϵ` | `{` |
| `⟨booleen⟩` | `true`, `false` | `]`, `)`, `,` |
| `⟨bloc⟩` | `{` | `on`, `uses`, `}` |
| `⟨instructions⟩` | `info`, `killMe`, `spawn`, `ϵ` | `}` |
| `⟨instruction⟩` | `info`, `killMe`, `spawn` | `info`, `killMe`, `spawn`, `}` |
| `⟨arguments⟩` | `,`, `ϵ` | `)` |
| `⟨expression⟩` | `chaine`, `id`, `nombre`, `true`, `false` | `)`, `,` |

Calculs importants :

- `FOLLOW(⟨agent⟩)` contient `FIRST(⟨programme⟩) − {ϵ} = {agent}` (règle 1 : `⟨agent⟩ ⟨programme⟩`)
  et `FOLLOW(⟨programme⟩) = {$}`, car `⟨programme⟩` peut être vide.
- `FOLLOW(⟨membre⟩)` = `FIRST(⟨membres⟩) − {ϵ}` ∪ `FOLLOW(⟨membres⟩)` = `{uses, on, }}`.
- `FOLLOW(⟨bloc⟩)` = `FOLLOW(⟨handler⟩)` = `FOLLOW(⟨membre⟩)`, car `⟨bloc⟩` est en fin de règle (10),
  (11) et `⟨handler⟩` est en fin de règle (7).
- `FOLLOW(⟨garde⟩) = FIRST(⟨bloc⟩) = {{}` (règle 11 : `⟨garde⟩` est juste avant `⟨bloc⟩`).
- `FOLLOW(⟨booleen⟩)` = `{]}` (règle 12) ∪ `FOLLOW(⟨expression⟩) = {), ,}` (règle 27).
- `FOLLOW(⟨arguments⟩) = {)}` : `⟨arguments⟩` est juste avant la parenthèse fermante du `spawn`.

## 02 | La grammaire est-elle LL(1) ?

Pour deux règles `A ::= α | β`, il faut :

1. `FIRST(α) ∩ FIRST(β) = ∅` ;
2. si `ϵ ∈ FIRST(β)`, alors `FIRST(α) ∩ FOLLOW(A) = ∅`.

Vérification pour les non-terminaux à plusieurs règles :

| Non-terminal | Alternatives | Test |
|---|---|---|
| `⟨programme⟩` | `{agent}` contre `{$}` (règle ϵ, FOLLOW) | disjoints |
| `⟨membres⟩` | `{uses, on}` contre `{}}` | disjoints |
| `⟨membre⟩` | `{uses}` contre `{on}` | disjoints |
| `⟨identifiants⟩` | `{,}` contre `{uses, on, }}` | disjoints |
| `⟨handler⟩` | `{Initialize}` contre `{Destroy}` | disjoints |
| `⟨garde⟩` | `{[}` contre `{{}` | disjoints |
| `⟨booleen⟩` | `{true}` contre `{false}` | disjoints |
| `⟨instructions⟩` | `{info, spawn, killMe}` contre `{}}` | disjoints |
| `⟨instruction⟩` | `{info}`, `{spawn}`, `{killMe}` | disjoints |
| `⟨arguments⟩` | `{,}` contre `{)}` | disjoints |
| `⟨expression⟩` | `{chaine}`, `{nombre}`, `{id}`, `{true, false}` | disjoints |

La grammaire est **LL(1)** : on choisit la règle en lisant un seul token.

La **factorisation à gauche** du `on` est nécessaire : sans la règle `⟨membre⟩ ::= on ⟨handler⟩`,
les règles `on Initialize ...` et `on Destroy ...` commenceraient toutes les deux par `on`, et il
faudrait lire deux tokens pour choisir (la condition 1 ne serait pas vraie).

## 03 | La table d'analyse M[X, a]

Construction (algorithme classique) : pour chaque règle numéro `n` : `⟨X⟩ ::= α`,
1. pour chaque terminal `a ∈ FIRST(α)`, mettre `(n)` dans `M[X, a]` ;
2. si `ϵ ∈ FIRST(α)`, mettre `(n)` dans `M[X, b]` pour chaque `b ∈ FOLLOW(X)`.

Une case vide est une erreur de syntaxe. (La colonne `typeof` est vide partout : `typeof` n'apparaît
qu'au milieu de la règle (20), jamais en tête d'une règle ; elle est omise.)

| | `agent` | `uses` | `on` | `Initialize` | `Destroy` | `[` | `]` | `true` | `false` | `info` | `spawn` | `killMe` | `id` | `chaine` | `nombre` | `{` | `}` | `(` | `)` | `,` | `$` |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| `⟨programme⟩` | (1) |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   | (2) |
| `⟨agent⟩` | (3) |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   |
| `⟨membres⟩` |   | (4) | (4) |   |   |   |   |   |   |   |   |   |   |   |   |   | (5) |   |   |   |   |
| `⟨membre⟩` |   | (6) | (7) |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   |
| `⟨identifiants⟩` |   | (9) | (9) |   |   |   |   |   |   |   |   |   |   |   |   |   | (9) |   |   | (8) |   |
| `⟨handler⟩` |   |   |   | (10) | (11) |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   |
| `⟨garde⟩` |   |   |   |   |   | (12) |   |   |   |   |   |   |   |   |   | (13) |   |   |   |   |   |
| `⟨booleen⟩` |   |   |   |   |   |   |   | (14) | (15) |   |   |   |   |   |   |   |   |   |   |   |   |
| `⟨bloc⟩` |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   | (16) |   |   |   |   |   |
| `⟨instructions⟩` |   |   |   |   |   |   |   |   |   | (17) | (17) | (17) |   |   |   |   | (18) |   |   |   |   |
| `⟨instruction⟩` |   |   |   |   |   |   |   |   |   | (19) | (20) | (21) |   |   |   |   |   |   |   |   |   |
| `⟨arguments⟩` |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   |   | (23) | (22) |   |
| `⟨expression⟩` |   |   |   |   |   |   |   | (27) | (27) |   |   |   | (26) | (24) | (25) |   |   |   |   |   |   |

Aucune case ne contient deux règles, ce qui confirme que la grammaire est LL(1).

## 04 | Nonrecursive predictive parsing

Algorithme classique. La pile `S` contient les symboles à reconnaître, le sommet est à
gauche dans les tableaux ci-dessous.

```text
begin
  a <- nextInputSymbol;
  push(S, $);  push(S, s0);               // s0 = ⟨programme⟩
  while topOf(S) ≠ $ do
    X <- topOf(S);
    if X = a then                          // terminal égal au token courant
      pop(S);  a <- nextInputSymbol;
    else if X is a terminal then
      Report an error;
    else if M[X, a] = (⟨X⟩ -> Y1 ... Yn) then
      print(⟨X⟩ -> Y1 ... Yn);             // la colonne « output »
      pop(S);
      for i <- n to 1 do push(S, Yi);
    else
      Report an error;
  end
end
```

## 05 | Exemple d'exécution

Entrée : `agent A { on Initialize { info("hi") } }`, soit les tokens
`agent id { on Initialize { info ( chaine ) } } $`.
La colonne **output** donne la règle utilisée ; `match` signifie qu'on consomme un terminal.

| # | Stack | Input | Output |
|---|---|---|---|
| 1 | `⟨programme⟩ $` | `agent id { on Initialize { info ( chaine ) } } $` | (1) `⟨programme⟩ ::= ⟨agent⟩ ⟨programme⟩` |
| 2 | `⟨agent⟩ ⟨programme⟩ $` | `agent id { on Initialize { info ( chaine ) } } $` | (3) `⟨agent⟩ ::= agent id { ⟨membres⟩ }` |
| 3 | `agent id { ⟨membres⟩ } ⟨programme⟩ $` | `agent id { on Initialize { info ( chaine ) } } $` | match `agent` |
| 4 | `id { ⟨membres⟩ } ⟨programme⟩ $` | `id { on Initialize { info ( chaine ) } } $` | match `id` |
| 5 | `{ ⟨membres⟩ } ⟨programme⟩ $` | `{ on Initialize { info ( chaine ) } } $` | match `{` |
| 6 | `⟨membres⟩ } ⟨programme⟩ $` | `on Initialize { info ( chaine ) } } $` | (4) `⟨membres⟩ ::= ⟨membre⟩ ⟨membres⟩` |
| 7 | `⟨membre⟩ ⟨membres⟩ } ⟨programme⟩ $` | `on Initialize { info ( chaine ) } } $` | (7) `⟨membre⟩ ::= on ⟨handler⟩` |
| 8 | `on ⟨handler⟩ ⟨membres⟩ } ⟨programme⟩ $` | `on Initialize { info ( chaine ) } } $` | match `on` |
| 9 | `⟨handler⟩ ⟨membres⟩ } ⟨programme⟩ $` | `Initialize { info ( chaine ) } } $` | (10) `⟨handler⟩ ::= Initialize ⟨bloc⟩` |
| 10 | `Initialize ⟨bloc⟩ ⟨membres⟩ } ⟨programme⟩ $` | `Initialize { info ( chaine ) } } $` | match `Initialize` |
| 11 | `⟨bloc⟩ ⟨membres⟩ } ⟨programme⟩ $` | `{ info ( chaine ) } } $` | (16) `⟨bloc⟩ ::= { ⟨instructions⟩ }` |
| 12 | `{ ⟨instructions⟩ } ⟨membres⟩ } ⟨programme⟩ $` | `{ info ( chaine ) } } $` | match `{` |
| 13 | `⟨instructions⟩ } ⟨membres⟩ } ⟨programme⟩ $` | `info ( chaine ) } } $` | (17) `⟨instructions⟩ ::= ⟨instruction⟩ ⟨instructions⟩` |
| 14 | `⟨instruction⟩ ⟨instructions⟩ } ⟨membres⟩ } ⟨programme⟩ $` | `info ( chaine ) } } $` | (19) `⟨instruction⟩ ::= info ( ⟨expression⟩ )` |
| 15 | `info ( ⟨expression⟩ ) ⟨instructions⟩ } ⟨membres⟩ } ⟨programme⟩ $` | `info ( chaine ) } } $` | match `info` |
| 16 | `( ⟨expression⟩ ) ⟨instructions⟩ } ⟨membres⟩ } ⟨programme⟩ $` | `( chaine ) } } $` | match `(` |
| 17 | `⟨expression⟩ ) ⟨instructions⟩ } ⟨membres⟩ } ⟨programme⟩ $` | `chaine ) } } $` | (24) `⟨expression⟩ ::= chaine` |
| 18 | `chaine ) ⟨instructions⟩ } ⟨membres⟩ } ⟨programme⟩ $` | `chaine ) } } $` | match `chaine` |
| 19 | `) ⟨instructions⟩ } ⟨membres⟩ } ⟨programme⟩ $` | `) } } $` | match `)` |
| 20 | `⟨instructions⟩ } ⟨membres⟩ } ⟨programme⟩ $` | `} } $` | (18) `⟨instructions⟩ ::= ϵ` |
| 21 | `} ⟨membres⟩ } ⟨programme⟩ $` | `} } $` | match `}` |
| 22 | `⟨membres⟩ } ⟨programme⟩ $` | `} $` | (5) `⟨membres⟩ ::= ϵ` |
| 23 | `} ⟨programme⟩ $` | `} $` | match `}` |
| 24 | `⟨programme⟩ $` | `$` | (2) `⟨programme⟩ ::= ϵ` |
| 25 | `$` | `$` | **accept** |

Les étapes où la règle est `ϵ` (règles (18), (5) et (2)) sont choisies parce que le token courant
est dans le `FOLLOW` du non-terminal : par exemple `}` est dans `FOLLOW(⟨instructions⟩)`.

## 06 | Lien avec `Parser.java`

| Non-terminal | Méthode du Parser | Comment la table s'y retrouve |
|---|---|---|
| `⟨programme⟩` | `parse()` | boucle `while (!check(EOF))` : `agent` = règle (1), `$` = règle (2) |
| `⟨agent⟩` | `parseAgent()` | `expect(AGENT)`, `expect(ID)`, `expect(LBRACE)`... |
| `⟨membres⟩` / `⟨membre⟩` | boucle de `parseAgent()` + `parseMember()` | `uses` ou `on` : on lit un membre ; `}` : règle ϵ, la boucle s'arrête |
| `⟨identifiants⟩` | `parseUses()` | `,` : un identifiant de plus ; sinon ϵ |
| `⟨handler⟩` | `parseMember()`, puis `parseInitialize()` / `parseDestroy()` | `Initialize` ou `Destroy` |
| `⟨garde⟩` / `⟨booleen⟩` | dans `parseDestroy()`, puis `parseBooleanExpression()` | `[` : règle (12) ; `{` : règle ϵ (13) |
| `⟨bloc⟩` / `⟨instructions⟩` | `parseBlock()` | boucle jusqu'à `}` |
| `⟨instruction⟩` | `parseStatement()` | `info`, `spawn` ou `killMe` |
| `⟨arguments⟩` | `parseSpawn()` | `,` : un argument de plus ; `)` : ϵ |
| `⟨expression⟩` | `parsePrimary()` (au niveau 2, `parseExpression()` gère aussi les opérateurs) | `chaine`, `nombre`, `id`, `true` ou `false` |

Quand une case de la table est vide, le Parser est dans la situation « token inattendu » : il signale
l'erreur avec `error(...)`, puis passe en **mode panique** : il jette des tokens jusqu'à un token de
l'ensemble `FIRST ∪ FOLLOW` de la règle (voir `PARSER.md`).

---

# Partie 2 : la grammaire complète (niveaux 1 et 2)

La partie 1 (paragraphes 00 à 06) garde la petite grammaire du niveau 1, avec la table dessinée en entier :
c'est la meilleure pour s'entraîner à la main. La partie 2 donne la grammaire **complète**, celle que
`Parser.java` accepte aujourd'hui. Les numéros de règles recommencent à (1).

IA : FIRST, FOLLOW et la table de cette partie ont été calculés par un script écrit avec l'aide de Claude (mêmes
algorithmes que les paragraphes 01 et 03), puis comparés à `Parser.java` sur 20 000 programmes générés au
hasard, valides et invalides : aucun désaccord.

## 07 | La grammaire complète

`id`, `chaine` et `nombre` sont les tokens `ID`, `STRING` et `NUMBER`. Tout le reste, sans `⟨ ⟩`, est un terminal.

```text
(1)   ⟨programme⟩         ::= ⟨import⟩ ⟨programme⟩
(2)   ⟨programme⟩         ::= ⟨agents⟩
(3)   ⟨agents⟩            ::= ⟨agent⟩ ⟨agents⟩
(4)   ⟨agents⟩            ::= ϵ
(5)   ⟨import⟩            ::= import id ⟨chemin⟩
(6)   ⟨chemin⟩            ::= . ⟨partie⟩
(7)   ⟨chemin⟩            ::= ϵ
(8)   ⟨partie⟩            ::= id ⟨chemin⟩
(9)   ⟨partie⟩            ::= *
(10)  ⟨agent⟩             ::= agent id { ⟨membres⟩ }
(11)  ⟨membres⟩           ::= ⟨membre⟩ ⟨membres⟩
(12)  ⟨membres⟩           ::= ϵ
(13)  ⟨membre⟩            ::= uses id ⟨capacites⟩
(14)  ⟨membre⟩            ::= on ⟨handler⟩
(15)  ⟨membre⟩            ::= ⟨declaration⟩
(16)  ⟨membre⟩            ::= ⟨methode⟩
(17)  ⟨capacites⟩         ::= , id ⟨capacites⟩
(18)  ⟨capacites⟩         ::= ϵ
(19)  ⟨handler⟩           ::= Initialize ⟨bloc⟩
(20)  ⟨handler⟩           ::= Destroy ⟨garde⟩ ⟨bloc⟩
(21)  ⟨garde⟩             ::= [ ⟨booleen⟩ ]
(22)  ⟨garde⟩             ::= ϵ
(23)  ⟨booleen⟩           ::= true
(24)  ⟨booleen⟩           ::= false
(25)  ⟨declaration⟩       ::= var id ⟨annotation⟩ ⟨valeur⟩
(26)  ⟨declaration⟩       ::= val id ⟨annotation⟩ ⟨valeur⟩
(27)  ⟨annotation⟩        ::= : ⟨type⟩
(28)  ⟨annotation⟩        ::= ϵ
(29)  ⟨valeur⟩            ::= = ⟨expression⟩
(30)  ⟨valeur⟩            ::= ϵ
(31)  ⟨type⟩              ::= id ⟨generiques⟩
(32)  ⟨generiques⟩        ::= < ⟨type⟩ ⟨suite_types⟩ >
(33)  ⟨generiques⟩        ::= ϵ
(34)  ⟨suite_types⟩       ::= , ⟨type⟩ ⟨suite_types⟩
(35)  ⟨suite_types⟩       ::= ϵ
(36)  ⟨methode⟩           ::= def id ( ⟨parametres⟩ ) ⟨annotation⟩ ⟨bloc⟩
(37)  ⟨parametres⟩        ::= ⟨parametre⟩ ⟨suite_parametres⟩
(38)  ⟨parametres⟩        ::= ϵ
(39)  ⟨suite_parametres⟩  ::= , ⟨parametre⟩ ⟨suite_parametres⟩
(40)  ⟨suite_parametres⟩  ::= ϵ
(41)  ⟨parametre⟩         ::= id : ⟨type⟩
(42)  ⟨bloc⟩              ::= { ⟨instructions⟩ }
(43)  ⟨instructions⟩      ::= ⟨instruction⟩ ⟨instructions⟩
(44)  ⟨instructions⟩      ::= ϵ
(45)  ⟨instruction⟩       ::= info ( ⟨expression⟩ )
(46)  ⟨instruction⟩       ::= spawn ( typeof ( id ) ⟨suite_expr⟩ )
(47)  ⟨instruction⟩       ::= killMe
(48)  ⟨instruction⟩       ::= ⟨declaration⟩
(49)  ⟨instruction⟩       ::= ⟨si⟩
(50)  ⟨instruction⟩       ::= while ( ⟨expression⟩ ) ⟨bloc⟩
(51)  ⟨instruction⟩       ::= return ⟨resultat⟩
(52)  ⟨instruction⟩       ::= ⟨reference⟩ ⟨appels⟩ ⟨valeur⟩
(53)  ⟨resultat⟩          ::= ⟨expression⟩
(54)  ⟨resultat⟩          ::= ϵ
(55)  ⟨si⟩                ::= if ( ⟨expression⟩ ) ⟨bloc⟩ ⟨sinon⟩
(56)  ⟨sinon⟩             ::= else ⟨apres_else⟩
(57)  ⟨sinon⟩             ::= ϵ
(58)  ⟨apres_else⟩        ::= ⟨si⟩
(59)  ⟨apres_else⟩        ::= ⟨bloc⟩
(60)  ⟨expression⟩        ::= ⟨et⟩ ⟨suite_ou⟩
(61)  ⟨suite_ou⟩          ::= || ⟨et⟩ ⟨suite_ou⟩
(62)  ⟨suite_ou⟩          ::= ϵ
(63)  ⟨et⟩                ::= ⟨egalite⟩ ⟨suite_et⟩
(64)  ⟨suite_et⟩          ::= && ⟨egalite⟩ ⟨suite_et⟩
(65)  ⟨suite_et⟩          ::= ϵ
(66)  ⟨egalite⟩           ::= ⟨comparaison⟩ ⟨suite_egalite⟩
(67)  ⟨suite_egalite⟩     ::= == ⟨comparaison⟩ ⟨suite_egalite⟩
(68)  ⟨suite_egalite⟩     ::= != ⟨comparaison⟩ ⟨suite_egalite⟩
(69)  ⟨suite_egalite⟩     ::= ϵ
(70)  ⟨comparaison⟩       ::= ⟨somme⟩ ⟨suite_comparaison⟩
(71)  ⟨suite_comparaison⟩ ::= < ⟨somme⟩ ⟨suite_comparaison⟩
(72)  ⟨suite_comparaison⟩ ::= > ⟨somme⟩ ⟨suite_comparaison⟩
(73)  ⟨suite_comparaison⟩ ::= <= ⟨somme⟩ ⟨suite_comparaison⟩
(74)  ⟨suite_comparaison⟩ ::= >= ⟨somme⟩ ⟨suite_comparaison⟩
(75)  ⟨suite_comparaison⟩ ::= ϵ
(76)  ⟨somme⟩             ::= ⟨produit⟩ ⟨suite_somme⟩
(77)  ⟨suite_somme⟩       ::= + ⟨produit⟩ ⟨suite_somme⟩
(78)  ⟨suite_somme⟩       ::= - ⟨produit⟩ ⟨suite_somme⟩
(79)  ⟨suite_somme⟩       ::= ϵ
(80)  ⟨produit⟩           ::= ⟨unaire⟩ ⟨suite_produit⟩
(81)  ⟨suite_produit⟩     ::= * ⟨unaire⟩ ⟨suite_produit⟩
(82)  ⟨suite_produit⟩     ::= / ⟨unaire⟩ ⟨suite_produit⟩
(83)  ⟨suite_produit⟩     ::= ϵ
(84)  ⟨unaire⟩            ::= ! ⟨unaire⟩
(85)  ⟨unaire⟩            ::= - ⟨unaire⟩
(86)  ⟨unaire⟩            ::= ⟨primaire⟩ ⟨appels⟩
(87)  ⟨appels⟩            ::= . id ( ⟨arguments⟩ ) ⟨appels⟩
(88)  ⟨appels⟩            ::= ϵ
(89)  ⟨primaire⟩          ::= chaine
(90)  ⟨primaire⟩          ::= nombre
(91)  ⟨primaire⟩          ::= ⟨booleen⟩
(92)  ⟨primaire⟩          ::= ⟨reference⟩
(93)  ⟨primaire⟩          ::= ( ⟨expression⟩ )
(94)  ⟨primaire⟩          ::= # ⟨collection⟩
(95)  ⟨primaire⟩          ::= new ⟨type⟩ ( ⟨arguments⟩ )
(96)  ⟨reference⟩         ::= id ⟨appel⟩
(97)  ⟨reference⟩         ::= this . id ⟨appel⟩
(98)  ⟨appel⟩             ::= ( ⟨arguments⟩ )
(99)  ⟨appel⟩             ::= ϵ
(100) ⟨arguments⟩         ::= ⟨expression⟩ ⟨suite_expr⟩
(101) ⟨arguments⟩         ::= ϵ
(102) ⟨suite_expr⟩        ::= , ⟨expression⟩ ⟨suite_expr⟩
(103) ⟨suite_expr⟩        ::= ϵ
(104) ⟨collection⟩        ::= [ ⟨expression⟩ ⟨suite_expr⟩ ]
(105) ⟨collection⟩        ::= { ⟨expression⟩ ⟨elements⟩ }
(106) ⟨elements⟩          ::= -> ⟨expression⟩ ⟨suite_paires⟩
(107) ⟨elements⟩          ::= ⟨suite_expr⟩
(108) ⟨suite_paires⟩      ::= , ⟨expression⟩ -> ⟨expression⟩ ⟨suite_paires⟩
(109) ⟨suite_paires⟩      ::= ϵ
```

Hors grammaire, le Parser accepte un `;` facultatif après `import`, `uses`, `info(...)`, `spawn(...)`, `killMe`,
une déclaration, une affectation, un appel et `return`. Et il refuse trois formes que la règle
(52) laisse passer : `x` tout seul (une instruction est une affectation ou un appel), `f() = 1`
et `x.f() = 1` (on n'affecte qu'une variable ou un champ).

### Éliminer la récursivité à gauche

On écrirait naturellement `⟨somme⟩ ::= ⟨somme⟩ + ⟨produit⟩ | ⟨produit⟩`. Mais une descente récursive
bouclerait : `parseAdditive()` s'appellerait elle-même sans lire de token. On applique la transformation classique
`A ::= A α | β` devient `A ::= β A'` et `A' ::= α A' | ϵ` :

```text
⟨somme⟩       ::= ⟨produit⟩ ⟨suite_somme⟩
⟨suite_somme⟩ ::= + ⟨produit⟩ ⟨suite_somme⟩ | - ⟨produit⟩ ⟨suite_somme⟩ | ϵ
```

Dans le code, `⟨suite_somme⟩` est la boucle `while (check(PLUS) || check(MINUS))` de `parseAdditive()`. La
boucle construit l'arbre **vers la gauche** : `5 - 3 - 1` donne bien `(5 - 3) - 1`.

### Une règle par niveau de priorité

`⟨expression⟩` (`||`) → `⟨et⟩` (`&&`) → `⟨egalite⟩` → `⟨comparaison⟩` → `⟨somme⟩` → `⟨produit⟩` → `⟨unaire⟩` →
`⟨primaire⟩`. Plus une règle est profonde, plus son opérateur est prioritaire : dans `1 + 2 * 3`, `⟨produit⟩` lit
`2 * 3` en entier avant que `⟨somme⟩` fasse l'addition. La grammaire n'est donc **pas ambiguë**.

### Factoriser à gauche

`x = 1`, `f(1)` et `l.add(1)` commencent toutes par `id`. La règle (52) lit la partie commune
(`⟨reference⟩ ⟨appels⟩`), puis `⟨valeur⟩` décide : `=` pour une affectation, sinon `ϵ`. De même, `#{1, 2}` et
`#{"a" -> 1}` ont le même début : `⟨elements⟩` choisit après la première expression, selon `->` ou non.

## 08 | FIRST et FOLLOW

Pour rester lisible, trois ensembles ont un nom :

- **INST** = `FIRST(⟨instruction⟩)` = `var`, `val`, `info`, `spawn`, `killMe`, `if`, `while`, `return`, `this`, `id`
- **MEMB** = `FIRST(⟨membre⟩)` = `uses`, `on`, `var`, `val`, `def`
- **EXPR** = `FIRST(⟨expression⟩)` = `this`, `id`, `chaine`, `nombre`, `true`, `false`, `new`, `#`, `!`, `-`, `(`

| Non-terminal | FIRST | FOLLOW |
|---|---|---|
| `⟨programme⟩` | `import`, `agent`, `ϵ` | `$` |
| `⟨agents⟩` | `agent`, `ϵ` | `$` |
| `⟨import⟩` | `import` | `import`, `agent`, `$` |
| `⟨chemin⟩` | `.`, `ϵ` | `import`, `agent`, `$` |
| `⟨partie⟩` | `id`, `*` | `import`, `agent`, `$` |
| `⟨agent⟩` | `agent` | `agent`, `$` |
| `⟨membres⟩` | **MEMB**, `ϵ` | `}` |
| `⟨membre⟩` | **MEMB** | **MEMB**, `}` |
| `⟨capacites⟩` | `,`, `ϵ` | **MEMB**, `}` |
| `⟨handler⟩` | `Initialize`, `Destroy` | **MEMB**, `}` |
| `⟨garde⟩` | `[`, `ϵ` | `{` |
| `⟨booleen⟩` | `true`, `false` | **INST**, **MEMB**, `\|\|`, `&&`, `==`, `!=`, `<`, `>`, `<=`, `>=`, `+`, `-`, `*`, `/`, `.`, `,`, `->`, `)`, `]`, `}` |
| `⟨declaration⟩` | `var`, `val` | **INST**, **MEMB**, `}` |
| `⟨annotation⟩` | `:`, `ϵ` | **INST**, **MEMB**, `=`, `{`, `}` |
| `⟨valeur⟩` | `=`, `ϵ` | **INST**, **MEMB**, `}` |
| `⟨type⟩` | `id` | **INST**, **MEMB**, `>`, `=`, `,`, `(`, `)`, `{`, `}` |
| `⟨generiques⟩` | `<`, `ϵ` | **INST**, **MEMB**, `>`, `=`, `,`, `(`, `)`, `{`, `}` |
| `⟨suite_types⟩` | `,`, `ϵ` | `>` |
| `⟨methode⟩` | `def` | **MEMB**, `}` |
| `⟨parametres⟩` | `id`, `ϵ` | `)` |
| `⟨suite_parametres⟩` | `,`, `ϵ` | `)` |
| `⟨parametre⟩` | `id` | `,`, `)` |
| `⟨bloc⟩` | `{` | **INST**, **MEMB**, `else`, `}` |
| `⟨instructions⟩` | **INST**, `ϵ` | `}` |
| `⟨instruction⟩` | **INST** | **INST**, `}` |
| `⟨resultat⟩` | **EXPR**, `ϵ` | **INST**, `}` |
| `⟨si⟩` | `if` | **INST**, `}` |
| `⟨sinon⟩` | `else`, `ϵ` | **INST**, `}` |
| `⟨apres_else⟩` | `if`, `{` | **INST**, `}` |
| `⟨expression⟩` | **EXPR** | **INST**, **MEMB**, `,`, `->`, `)`, `]`, `}` |
| `⟨suite_ou⟩` | `\|\|`, `ϵ` | **INST**, **MEMB**, `,`, `->`, `)`, `]`, `}` |
| `⟨et⟩` | **EXPR** | **INST**, **MEMB**, `\|\|`, `,`, `->`, `)`, `]`, `}` |
| `⟨suite_et⟩` | `&&`, `ϵ` | **INST**, **MEMB**, `\|\|`, `,`, `->`, `)`, `]`, `}` |
| `⟨egalite⟩` | **EXPR** | **INST**, **MEMB**, `\|\|`, `&&`, `,`, `->`, `)`, `]`, `}` |
| `⟨suite_egalite⟩` | `==`, `!=`, `ϵ` | **INST**, **MEMB**, `\|\|`, `&&`, `,`, `->`, `)`, `]`, `}` |
| `⟨comparaison⟩` | **EXPR** | **INST**, **MEMB**, `\|\|`, `&&`, `==`, `!=`, `,`, `->`, `)`, `]`, `}` |
| `⟨suite_comparaison⟩` | `<`, `>`, `<=`, `>=`, `ϵ` | **INST**, **MEMB**, `\|\|`, `&&`, `==`, `!=`, `,`, `->`, `)`, `]`, `}` |
| `⟨somme⟩` | **EXPR** | **INST**, **MEMB**, `\|\|`, `&&`, `==`, `!=`, `<`, `>`, `<=`, `>=`, `,`, `->`, `)`, `]`, `}` |
| `⟨suite_somme⟩` | `+`, `-`, `ϵ` | **INST**, **MEMB**, `\|\|`, `&&`, `==`, `!=`, `<`, `>`, `<=`, `>=`, `,`, `->`, `)`, `]`, `}` |
| `⟨produit⟩` | **EXPR** | **INST**, **MEMB**, `\|\|`, `&&`, `==`, `!=`, `<`, `>`, `<=`, `>=`, `+`, `-`, `,`, `->`, `)`, `]`, `}` |
| `⟨suite_produit⟩` | `*`, `/`, `ϵ` | **INST**, **MEMB**, `\|\|`, `&&`, `==`, `!=`, `<`, `>`, `<=`, `>=`, `+`, `-`, `,`, `->`, `)`, `]`, `}` |
| `⟨unaire⟩` | **EXPR** | **INST**, **MEMB**, `\|\|`, `&&`, `==`, `!=`, `<`, `>`, `<=`, `>=`, `+`, `-`, `*`, `/`, `,`, `->`, `)`, `]`, `}` |
| `⟨appels⟩` | `.`, `ϵ` | **INST**, **MEMB**, `\|\|`, `&&`, `==`, `!=`, `<`, `>`, `<=`, `>=`, `+`, `-`, `*`, `/`, `=`, `,`, `->`, `)`, `]`, `}` |
| `⟨primaire⟩` | `this`, `id`, `chaine`, `nombre`, `true`, `false`, `new`, `#`, `(` | **INST**, **MEMB**, `\|\|`, `&&`, `==`, `!=`, `<`, `>`, `<=`, `>=`, `+`, `-`, `*`, `/`, `.`, `,`, `->`, `)`, `]`, `}` |
| `⟨reference⟩` | `this`, `id` | **INST**, **MEMB**, `\|\|`, `&&`, `==`, `!=`, `<`, `>`, `<=`, `>=`, `+`, `-`, `*`, `/`, `=`, `.`, `,`, `->`, `)`, `]`, `}` |
| `⟨appel⟩` | `(`, `ϵ` | **INST**, **MEMB**, `\|\|`, `&&`, `==`, `!=`, `<`, `>`, `<=`, `>=`, `+`, `-`, `*`, `/`, `=`, `.`, `,`, `->`, `)`, `]`, `}` |
| `⟨arguments⟩` | **EXPR**, `ϵ` | `)` |
| `⟨suite_expr⟩` | `,`, `ϵ` | `)`, `]`, `}` |
| `⟨collection⟩` | `[`, `{` | **INST**, **MEMB**, `\|\|`, `&&`, `==`, `!=`, `<`, `>`, `<=`, `>=`, `+`, `-`, `*`, `/`, `.`, `,`, `->`, `)`, `]`, `}` |
| `⟨elements⟩` | `,`, `->`, `ϵ` | `}` |
| `⟨suite_paires⟩` | `,`, `ϵ` | `}` |

Pourquoi `FOLLOW(⟨expression⟩)` contient INST et MEMB : `⟨expression⟩` peut finir une déclaration
(`var x = 1`), et rien ne sépare une déclaration de la suivante, puisque le `;` est facultatif.

## 09 | La table d'analyse

Avec 51 non-terminaux et 49 terminaux, un grand tableau serait illisible. On donne donc, pour chaque ligne `M[X, ·]`,
les cases remplies : « (n) sur `a`, `b` » veut dire `M[X, a] = M[X, b] = (n)`. Toutes les autres cases sont
vides : erreur de syntaxe.

| X | Cases remplies |
|---|---|
| `⟨programme⟩` | (1) sur `import` ; (2) sur `agent`, `$` |
| `⟨agents⟩` | (3) sur `agent` ; (4) sur `$` |
| `⟨import⟩` | (5) sur `import` |
| `⟨chemin⟩` | (6) sur `.` ; (7) sur `import`, `agent`, `$` |
| `⟨partie⟩` | (8) sur `id` ; (9) sur `*` |
| `⟨agent⟩` | (10) sur `agent` |
| `⟨membres⟩` | (11) sur **MEMB** ; (12) sur `}` |
| `⟨membre⟩` | (13) sur `uses` ; (14) sur `on` ; (15) sur `var`, `val` ; (16) sur `def` |
| `⟨capacites⟩` | (17) sur `,` ; (18) sur **MEMB**, `}` |
| `⟨handler⟩` | (19) sur `Initialize` ; (20) sur `Destroy` |
| `⟨garde⟩` | (21) sur `[` ; (22) sur `{` |
| `⟨booleen⟩` | (23) sur `true` ; (24) sur `false` |
| `⟨declaration⟩` | (25) sur `var` ; (26) sur `val` |
| `⟨annotation⟩` | (27) sur `:` ; (28) sur **INST**, **MEMB**, `=`, `{`, `}` |
| `⟨valeur⟩` | (29) sur `=` ; (30) sur **INST**, **MEMB**, `}` |
| `⟨type⟩` | (31) sur `id` |
| `⟨generiques⟩` | (32) sur `<` ; (33) sur **INST**, **MEMB**, `>`, `=`, `,`, `(`, `)`, `{`, `}` |
| `⟨suite_types⟩` | (34) sur `,` ; (35) sur `>` |
| `⟨methode⟩` | (36) sur `def` |
| `⟨parametres⟩` | (37) sur `id` ; (38) sur `)` |
| `⟨suite_parametres⟩` | (39) sur `,` ; (40) sur `)` |
| `⟨parametre⟩` | (41) sur `id` |
| `⟨bloc⟩` | (42) sur `{` |
| `⟨instructions⟩` | (43) sur **INST** ; (44) sur `}` |
| `⟨instruction⟩` | (45) sur `info` ; (46) sur `spawn` ; (47) sur `killMe` ; (48) sur `var`, `val` ; (49) sur `if` ; (50) sur `while` ; (51) sur `return` ; (52) sur `this`, `id` |
| `⟨resultat⟩` | (53) sur **EXPR** ; (54) sur **INST**, `}` |
| `⟨si⟩` | (55) sur `if` |
| `⟨sinon⟩` | (56) sur `else` ; (57) sur **INST**, `}` |
| `⟨apres_else⟩` | (58) sur `if` ; (59) sur `{` |
| `⟨expression⟩` | (60) sur **EXPR** |
| `⟨suite_ou⟩` | (61) sur `\|\|` ; (62) sur **INST**, **MEMB**, `,`, `->`, `)`, `]`, `}` |
| `⟨et⟩` | (63) sur **EXPR** |
| `⟨suite_et⟩` | (64) sur `&&` ; (65) sur **INST**, **MEMB**, `\|\|`, `,`, `->`, `)`, `]`, `}` |
| `⟨egalite⟩` | (66) sur **EXPR** |
| `⟨suite_egalite⟩` | (67) sur `==` ; (68) sur `!=` ; (69) sur **INST**, **MEMB**, `\|\|`, `&&`, `,`, `->`, `)`, `]`, `}` |
| `⟨comparaison⟩` | (70) sur **EXPR** |
| `⟨suite_comparaison⟩` | (71) sur `<` ; (72) sur `>` ; (73) sur `<=` ; (74) sur `>=` ; (75) sur **INST**, **MEMB**, `\|\|`, `&&`, `==`, `!=`, `,`, `->`, `)`, `]`, `}` |
| `⟨somme⟩` | (76) sur **EXPR** |
| `⟨suite_somme⟩` | (77) sur `+` ; (78) sur `-` ; (79) sur **INST**, **MEMB**, `\|\|`, `&&`, `==`, `!=`, `<`, `>`, `<=`, `>=`, `,`, `->`, `)`, `]`, `}` |
| `⟨produit⟩` | (80) sur **EXPR** |
| `⟨suite_produit⟩` | (81) sur `*` ; (82) sur `/` ; (83) sur **INST**, **MEMB**, `\|\|`, `&&`, `==`, `!=`, `<`, `>`, `<=`, `>=`, `+`, `-`, `,`, `->`, `)`, `]`, `}` |
| `⟨unaire⟩` | (84) sur `!` ; (85) sur `-` ; (86) sur `this`, `id`, `chaine`, `nombre`, `true`, `false`, `new`, `#`, `(` |
| `⟨appels⟩` | (87) sur `.` ; (88) sur **INST**, **MEMB**, `\|\|`, `&&`, `==`, `!=`, `<`, `>`, `<=`, `>=`, `+`, `-`, `*`, `/`, `=`, `,`, `->`, `)`, `]`, `}` |
| `⟨primaire⟩` | (89) sur `chaine` ; (90) sur `nombre` ; (91) sur `true`, `false` ; (92) sur `this`, `id` ; (93) sur `(` ; (94) sur `#` ; (95) sur `new` |
| `⟨reference⟩` | (96) sur `id` ; (97) sur `this` |
| `⟨appel⟩` | (98) sur `(` ; (99) sur **INST**, **MEMB**, `\|\|`, `&&`, `==`, `!=`, `<`, `>`, `<=`, `>=`, `+`, `-`, `*`, `/`, `=`, `.`, `,`, `->`, `)`, `]`, `}` |
| `⟨arguments⟩` | (100) sur **EXPR** ; (101) sur `)` |
| `⟨suite_expr⟩` | (102) sur `,` ; (103) sur `)`, `]`, `}` |
| `⟨collection⟩` | (104) sur `[` ; (105) sur `{` |
| `⟨elements⟩` | (106) sur `->` ; (107) sur `,`, `}` |
| `⟨suite_paires⟩` | (108) sur `,` ; (109) sur `}` |

## 10 | La grammaire complète est-elle LL(1) ?

**Oui, sauf une case.** Partout ailleurs, chaque case contient au plus une règle. Les deux cases en conflit sont
sur la même ligne, pour la même raison :

```text
M[⟨resultat⟩, id]   = (53) et (54)
M[⟨resultat⟩, this] = (53) et (54)
```

Le cas concret :

```sarl
return
x = 1
```

Après `return`, le token courant est `id`. Est-ce le début de la valeur renvoyée (règle (53), car `id` est dans
`FIRST(⟨expression⟩)`), ou un `return` vide suivi de l'instruction `x = 1` (règle (54), car `id` est dans
`FOLLOW(⟨resultat⟩)`) ? La condition 2 du paragraphe 02 n'est pas vérifiée.

**Notre solution** : le Parser choisit toujours la règle (53), « `return x` renvoie `x` ». C'est la même idée que pour le
`else` flottant : on garde la grammaire et on fixe une priorité. En pratique cela ne gêne personne : un
`return` vide est la dernière instruction de son bloc (suivi de `}`), car tout ce qui le suit ne s'exécuterait
jamais. Sinon, il suffit d'écrire `return;`.

Le **`else` flottant** (`if (a) if (b) x else y`), exemple classique de conflit, n'existe pas ici : les accolades
sont obligatoires, donc on sait toujours à quel `if` appartient le `else`.

## 11 | Exemple : `i = i + 1`

On part de `⟨instruction⟩`. Dans le programme, l'instruction est suivie de `}`, noté `$` ici : c'est lui qui fait
choisir les règles `ϵ` de la fin.

| # | Stack | Input | Output |
|---|---|---|---|
| 1 | `⟨instruction⟩ $` | `id = id + nombre $` | (52) `⟨instruction⟩ ::= ⟨reference⟩ ⟨appels⟩ ⟨valeur⟩` |
| 2 | `⟨reference⟩ ⟨appels⟩ ⟨valeur⟩ $` | `id = id + nombre $` | (96) `⟨reference⟩ ::= id ⟨appel⟩` |
| 3 | `id ⟨appel⟩ ⟨appels⟩ ⟨valeur⟩ $` | `id = id + nombre $` | match `id` |
| 4 | `⟨appel⟩ ⟨appels⟩ ⟨valeur⟩ $` | `= id + nombre $` | (99) `⟨appel⟩ ::= ϵ` |
| 5 | `⟨appels⟩ ⟨valeur⟩ $` | `= id + nombre $` | (88) `⟨appels⟩ ::= ϵ` |
| 6 | `⟨valeur⟩ $` | `= id + nombre $` | (29) `⟨valeur⟩ ::= = ⟨expression⟩` |
| 7 | `= ⟨expression⟩ $` | `= id + nombre $` | match `=` |
| 8 | `⟨expression⟩ $` | `id + nombre $` | (60) `⟨expression⟩ ::= ⟨et⟩ ⟨suite_ou⟩` |
| 9 | `⟨et⟩ ⟨suite_ou⟩ $` | `id + nombre $` | (63) `⟨et⟩ ::= ⟨egalite⟩ ⟨suite_et⟩` |
| 10 | `⟨egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `id + nombre $` | (66) `⟨egalite⟩ ::= ⟨comparaison⟩ ⟨suite_egalite⟩` |
| 11 | `⟨comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `id + nombre $` | (70) `⟨comparaison⟩ ::= ⟨somme⟩ ⟨suite_comparaison⟩` |
| 12 | `⟨somme⟩ ⟨suite_comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `id + nombre $` | (76) `⟨somme⟩ ::= ⟨produit⟩ ⟨suite_somme⟩` |
| 13 | `⟨produit⟩ ⟨suite_somme⟩ ⟨suite_comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `id + nombre $` | (80) `⟨produit⟩ ::= ⟨unaire⟩ ⟨suite_produit⟩` |
| 14 | `⟨unaire⟩ ⟨suite_produit⟩ ⟨suite_somme⟩ ⟨suite_comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `id + nombre $` | (86) `⟨unaire⟩ ::= ⟨primaire⟩ ⟨appels⟩` |
| 15 | `⟨primaire⟩ ⟨appels⟩ ⟨suite_produit⟩ ⟨suite_somme⟩ ⟨suite_comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `id + nombre $` | (92) `⟨primaire⟩ ::= ⟨reference⟩` |
| 16 | `⟨reference⟩ ⟨appels⟩ ⟨suite_produit⟩ ⟨suite_somme⟩ ⟨suite_comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `id + nombre $` | (96) `⟨reference⟩ ::= id ⟨appel⟩` |
| 17 | `id ⟨appel⟩ ⟨appels⟩ ⟨suite_produit⟩ ⟨suite_somme⟩ ⟨suite_comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `id + nombre $` | match `id` |
| 18 | `⟨appel⟩ ⟨appels⟩ ⟨suite_produit⟩ ⟨suite_somme⟩ ⟨suite_comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `+ nombre $` | (99) `⟨appel⟩ ::= ϵ` |
| 19 | `⟨appels⟩ ⟨suite_produit⟩ ⟨suite_somme⟩ ⟨suite_comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `+ nombre $` | (88) `⟨appels⟩ ::= ϵ` |
| 20 | `⟨suite_produit⟩ ⟨suite_somme⟩ ⟨suite_comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `+ nombre $` | (83) `⟨suite_produit⟩ ::= ϵ` |
| 21 | `⟨suite_somme⟩ ⟨suite_comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `+ nombre $` | (77) `⟨suite_somme⟩ ::= + ⟨produit⟩ ⟨suite_somme⟩` |
| 22 | `+ ⟨produit⟩ ⟨suite_somme⟩ ⟨suite_comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `+ nombre $` | match `+` |
| 23 | `⟨produit⟩ ⟨suite_somme⟩ ⟨suite_comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `nombre $` | (80) `⟨produit⟩ ::= ⟨unaire⟩ ⟨suite_produit⟩` |
| 24 | `⟨unaire⟩ ⟨suite_produit⟩ ⟨suite_somme⟩ ⟨suite_comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `nombre $` | (86) `⟨unaire⟩ ::= ⟨primaire⟩ ⟨appels⟩` |
| 25 | `⟨primaire⟩ ⟨appels⟩ ⟨suite_produit⟩ ⟨suite_somme⟩ ⟨suite_comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `nombre $` | (90) `⟨primaire⟩ ::= nombre` |
| 26 | `nombre ⟨appels⟩ ⟨suite_produit⟩ ⟨suite_somme⟩ ⟨suite_comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `nombre $` | match `nombre` |
| 27 | `⟨appels⟩ ⟨suite_produit⟩ ⟨suite_somme⟩ ⟨suite_comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `$` | (88) `⟨appels⟩ ::= ϵ` |
| 28 | `⟨suite_produit⟩ ⟨suite_somme⟩ ⟨suite_comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `$` | (83) `⟨suite_produit⟩ ::= ϵ` |
| 29 | `⟨suite_somme⟩ ⟨suite_comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `$` | (79) `⟨suite_somme⟩ ::= ϵ` |
| 30 | `⟨suite_comparaison⟩ ⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `$` | (75) `⟨suite_comparaison⟩ ::= ϵ` |
| 31 | `⟨suite_egalite⟩ ⟨suite_et⟩ ⟨suite_ou⟩ $` | `$` | (69) `⟨suite_egalite⟩ ::= ϵ` |
| 32 | `⟨suite_et⟩ ⟨suite_ou⟩ $` | `$` | (65) `⟨suite_et⟩ ::= ϵ` |
| 33 | `⟨suite_ou⟩ $` | `$` | (62) `⟨suite_ou⟩ ::= ϵ` |
| 34 | `$` | `$` | **accept** |

Beaucoup d'étapes ne font que descendre les niveaux de priorité et les refermer avec `ϵ` : c'est le prix de
la grammaire sans ambiguïté. Dans `Parser.java`, ce sont de simples appels de méthodes.

## 12 | Lien avec `Parser.java` (niveau 2)

| Non-terminal | Méthode du Parser |
|---|---|
| `⟨import⟩`, `⟨chemin⟩`, `⟨partie⟩` | `parseImport()` |
| `⟨membre⟩` | `parseMember()` |
| `⟨declaration⟩`, `⟨annotation⟩`, `⟨valeur⟩` | `parseVarDecl()` (champ **et** variable locale) |
| `⟨type⟩`, `⟨generiques⟩`, `⟨suite_types⟩` | `parseType()` (récursive : `Map<String, List<Integer>>`) |
| `⟨methode⟩`, `⟨parametres⟩`, `⟨parametre⟩` | `parseMethod()` |
| `⟨instruction⟩` | `parseStatement()`, puis `parseIdStatement()` pour la règle (52) et `parseAssignRest()` après `=` |
| `⟨resultat⟩` | `parseReturn()` |
| `⟨si⟩`, `⟨sinon⟩`, `⟨apres_else⟩` | `parseIf()` (qui s'appelle elle-même pour `else if`) |
| règle (50) | `parseWhile()` |
| `⟨expression⟩` / `⟨suite_ou⟩` | `parseExpression()` |
| `⟨et⟩`, `⟨egalite⟩`, `⟨comparaison⟩`, `⟨somme⟩`, `⟨produit⟩` et leurs suites | `parseAnd()`, `parseEquality()`, `parseComparison()`, `parseAdditive()`, `parseMultiplicative()` |
| `⟨unaire⟩` | `parseUnary()` |
| `⟨appels⟩` | `parsePostfix()` |
| `⟨primaire⟩`, `⟨reference⟩`, `⟨appel⟩` | `parsePrimary()`, `parseCall()` |
| `⟨arguments⟩`, `⟨suite_expr⟩` | `parseArguments()`, `parseElementsUntil()`, boucle de `parseSpawn()` |
| `⟨collection⟩`, `⟨elements⟩` | `parseCollectionLiteral()` |
| `⟨suite_paires⟩` | `parseMapRest()` |
| `new ⟨type⟩ ( ⟨arguments⟩ )` | `parseNew()` |

# Grammaire Level 1

Cette grammaire décrit le sous-ensemble SARL accepté par le projet. La notation
utilise `ε` pour une règle vide.

## Périmètre

Le niveau 1 est **entièrement implémenté** : `agent`, `uses`, `on Initialize { ... }`,
`on Destroy [garde] { ... }`, et dans les corps `info(...)`, `spawn(typeof(X), ...)` et `killMe`.

## Règles

```text
<programme>  -> <agent> <programme> | ε
<agent>      -> agent identifiant { <membres> }
<membres>    -> <membre> <membres> | ε
<membre>     -> uses identifiant <identifiants>
              | on <handler>
<identifiants> -> , identifiant <identifiants> | ε
<handler>    -> Initialize <bloc>
              | Destroy <garde> <bloc>
<garde>      -> [ <booleen> ] | ε
<booleen>    -> true | false
<bloc>       -> { <instructions> }
<instructions> -> <instruction> <instructions> | ε
<instruction> -> info ( <expression> )
              | spawn ( typeof ( identifiant ) <arguments> )
              | killMe
<arguments>  -> , <expression> <arguments> | ε
<expression> -> chaine | nombre | identifiant | true | false
```

Un `;` facultatif est accepté après `uses ...`, `info(...)`, `spawn(...)` et `killMe`.

## Factorisation

Les deux alternatives `on Initialize ...` et `on Destroy ...` commencent toutes
les deux par `on`. Elles sont factorisées dans `<membre> -> on <handler>`.
`Parser.parseMember()` lit `on`, puis regarde le token suivant pour choisir entre
`parseInitialize` et `parseDestroy`.

Cette factorisation évite à l'analyseur de devoir deviner une règle avec plusieurs
tokens possibles.

## FIRST et FOLLOW

`$` représente la fin du fichier.

| Non-terminal | FIRST | FOLLOW |
|---|---|---|
| `<programme>` | `agent`, `ε` | `$` |
| `<agent>` | `agent` | `agent`, `$` |
| `<membres>` | `uses`, `on`, `ε` | `}` |
| `<membre>` | `uses`, `on` | `uses`, `on`, `}` |
| `<identifiants>` | `,`, `ε` | `uses`, `on`, `}` |
| `<handler>` | `Initialize`, `Destroy` | `uses`, `on`, `}` |
| `<garde>` | `[`, `ε` | `{` |
| `<booleen>` | `true`, `false` | `]`, `,`, `)` |
| `<bloc>` | `{` | `uses`, `on`, `}` |
| `<instructions>` | `info`, `spawn`, `killMe`, `ε` | `}` |
| `<instruction>` | `info`, `spawn`, `killMe` | `info`, `spawn`, `killMe`, `}` |
| `<arguments>` | `,`, `ε` | `)` |
| `<expression>` | chaîne, nombre, identifiant, `true`, `false` | `,`, `)` |

## Grammaire LL(1)

Les alternatives commencent par des tokens différents. Pour les règles qui peuvent
être vides, FIRST ne chevauche pas FOLLOW :

- `<programme>` : `{agent}` contre `{$}` ;
- `<membres>` : `{uses, on}` contre `{}}` ;
- `<identifiants>` : `{,}` contre `{uses, on, }}` ;
- `<garde>` : `{[}` contre `{{}` ;
- `<instructions>` : `{info, spawn, killMe}` contre `{}}` ;
- `<arguments>` : `{,}` contre `{)}`.

Le parser peut donc choisir une règle en regardant un seul token.

## Mode panique

Après une erreur, le parser saute les tokens jusqu'à un ensemble de synchronisation :

| Zone | Tokens de synchronisation |
|---|---|
| Après une erreur de fichier ou d'agent | `agent`, fin de fichier |
| Après une erreur de membre | `uses`, `on`, `}` |
| Après une erreur d'instruction | `info`, `spawn`, `killMe`, `}` |

## Tokens réservés

Dans ce projet, les mots suivants sont réservés par le lexer :

- `agent`
- `uses`
- `on`
- `Initialize`
- `Destroy`
- `info`
- `spawn`
- `typeof`
- `killMe`
- `true`
- `false`

## Limitations Level 1 (et erreur produite)

| Cas | Erreur |
|---|---|
| garde sur `on Initialize` (`on Initialize [x] { }`) | `UNSUPPORTED_FEATURE` |
| garde de `on Destroy` autre que `true` / `false` (`[x]`, `[a > 1]`) | `UNSUPPORTED_FEATURE` |
| garde vide `[]` ou `]` manquant | `SYNTAX_ERROR` |
| deux `on Initialize` ou deux `on Destroy` dans le même agent | `DUPLICATE_HANDLER` |
| `uses` avec une capacité autre que `Lifecycle` ou `Logging` | `UNSUPPORTED_FEATURE` |
| `spawn` sans `typeof` (`spawn(X)`, `spawn(3, typeof(X))`), `spawn(` mal fermé, `typeof` sans nom | `MALFORMED_SPAWN` |
| `spawn(typeof(X))` avec `X` qui n'est déclaré nulle part | `UNKNOWN_AGENT_TYPE` |
| autres handlers (`on MonEvent`), autres membres, expressions arithmétiques, variables, méthodes | `UNSUPPORTED_FEATURE` (niveau 2) |

Simplification assumée : comme dans les exemples du groupe, `info`, `spawn` et `killMe` ne demandent
pas d'écrire `uses Logging` / `uses Lifecycle` (en vrai SARL, il le faudrait).

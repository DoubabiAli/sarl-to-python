# La grammaire acceptée (niveaux 1 et 2)

Cette page décrit le sous-ensemble SARL accepté par le projet, dans une écriture facile à lire. La version
« exercice » (règles numérotées, FIRST, FOLLOW, table d'analyse) est dans `TABLE_LL1.md`.

IA : page mise à jour avec l'aide de Claude, à relire par le groupe.

Notations : `ε` = rien ; `[ x ]` = facultatif ; `{ x }` = répété 0 fois ou plus ; `|` = ou. Les symboles du
langage sont entre guillemets quand ils pourraient être confondus : `"["`, `"{"`.

## 1. Le fichier et les agents

```text
<programme>   -> { <import> } { <agent> }
<import>      -> import identifiant { . identifiant } [ . * ]
<agent>       -> agent identifiant "{" { <membre> } "}"
<membre>      -> uses identifiant { , identifiant }
               | on Initialize <bloc>
               | on Destroy [ "[" <booleen> "]" ] <bloc>
               | on identifiant [ "[" <expression> "]" ] <bloc>      (niveau 4 : on Ping [garde])
               | <declaration>                          (un champ de l'agent)
               | <methode>
<methode>     -> def identifiant "(" [ <parametre> { , <parametre> } ] ")" [ : <type> ] <bloc>
<parametre>   -> identifiant : <type>
<declaration> -> ( var | val ) identifiant [ : <type> ] [ = <expression> ]
<type>        -> identifiant [ "<" <type> { , <type> } ">" ]
```

Les imports sont **avant** les agents. Une même règle `<declaration>` sert pour un champ et pour une variable
locale : c'est l'endroit où elle apparaît qui fait la différence.

## 2. Les instructions

```text
<bloc>        -> "{" { <instruction> } "}"
<instruction> -> info ( <expression> )
               | spawn ( typeof ( identifiant ) { , <expression> } )
               | killMe
               | <declaration>
               | <cible> = <expression>
               | <appel>
               | <si>
               | while ( <expression> ) <bloc>
               | return [ <expression> ]
<si>          -> if ( <expression> ) <bloc> [ else ( <si> | <bloc> ) ]
<cible>       -> identifiant | this . identifiant
```

Les accolades sont **obligatoires** après `if`, `else` et `while`. Un `;` est accepté, mais facultatif, à la fin d'un
import, d'un `uses`, d'une déclaration et de toute instruction sans bloc.

## 3. Les expressions

Une règle par niveau de priorité, de la plus faible à la plus forte :

```text
<expression>  -> <et> { || <et> }
<et>          -> <egalite> { && <egalite> }
<egalite>     -> <comparaison> { ( == | != ) <comparaison> }
<comparaison> -> <somme> { ( < | > | <= | >= ) <somme> }
<somme>       -> <produit> { ( + | - ) <produit> }
<produit>     -> <unaire> { ( * | / ) <unaire> }
<unaire>      -> ( ! | - ) <unaire> | <postfixe>
<postfixe>    -> <primaire> { . identifiant ( <arguments> ) }
<primaire>    -> chaine | nombre | <booleen>
               | identifiant [ ( <arguments> ) ]         (nom, ou appel d'une méthode de l'agent)
               | this . identifiant [ ( <arguments> ) ]
               | ( <expression> )
               | # "[" <expression> { , <expression> } "]"                                  (liste)
               | # "{" <expression> { , <expression> } "}"                                  (ensemble)
               | # "{" <expression> -> <expression> { , <expression> -> <expression> } "}"  (map)
               | new <type> ( <arguments> )
<arguments>   -> [ <expression> { , <expression> } ]
<booleen>     -> true | false
```

`<appel>` (instruction) est un `<postfixe>` qui se termine par un appel : `f(1)`, `this.f(1)`, `liste.add(2)`.

## 4. Choisir une règle avec un seul token

- **Factorisation à gauche.** `on Initialize`, `on Destroy` et `on Ping` commencent par `on` : `parseMember()` lit `on`, puis
  regarde le token suivant. `x = 1`, `f(1)` et `l.add(1)` commencent par un nom : `parseIdStatement()` lit la partie
  commune, puis `=` décide. `#{1}` et `#{"a" -> 1}` : `parseCollectionLiteral()` lit la première expression, puis
  `->` décide.
- **Récursivité à gauche.** Les répétitions `{ + <produit> }` remplacent une règle récursive à gauche, qui
  ferait boucler la descente récursive.
- **La seule exception LL(1)** est `return` suivi d'un nom : `return x` est toujours lu comme « renvoie `x` ». Voir
  `TABLE_LL1.md`, §10.

## 5. Mode panique

Après une erreur, le Parser saute les tokens jusqu'à un ensemble de synchronisation (`FIRST ∪ FOLLOW`) :

| Zone | Tokens de synchronisation |
|---|---|
| import | `import`, `agent`, fin de fichier |
| agent | `agent`, fin de fichier |
| membre d'un agent | `uses`, `on`, `var`, `val`, `def`, `}` |
| instruction | `info`, `spawn`, `killMe`, `var`, `val`, `if`, `while`, `return`, identifiant, `this`, `}` |

## 6. Mots réservés par le Lexer

- niveau 1 : `agent`, `uses`, `on`, `Initialize`, `Destroy`, `info`, `spawn`, `typeof`, `killMe`, `true`, `false` ;
- niveau 2 : `var`, `val`, `def`, `if`, `else`, `while`, `return`, `new`, `import`, `this`.

- niveau 4 : `event`, `emit`, `occurrence`, `capacity`, `skill`, `implements`, `setSkill`.

Les noms de types (`int`, `String`, `List`...) sont de simples identifiants.

Ce qui n'est pas supporté, avec l'erreur produite, est dans `NIVEAU2_LIMITES.md`.

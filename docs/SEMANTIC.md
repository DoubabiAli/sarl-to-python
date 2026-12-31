# L'analyse sémantique (`Semantic.java`, `SymbolTable.java`)

Notion classique : « program checking ».

## 1. À quoi ça sert

Après le Parser, la **syntaxe** est correcte : les mots sont dans le bon ordre. Mais le programme
peut avoir un **sens** faux. Exemples que le Parser ne voit pas :

```sarl
agent A {}
agent A {}                          // deux agents du même nom
agent B { on Initialize { spawn(typeof(Z)) } }   // Z n'existe pas
agent C { on Initialize {} on Initialize {} }    // deux handlers Initialize
```

Le Semantic regarde l'arbre et signale ces erreurs, avec la ligne et la colonne du nœud fautif.

Le `Transpiler` ne lance le Semantic que s'il n'y a eu **aucune erreur** avant (lexicale ou
syntaxique).

## 2. La table des symboles

`SymbolTable` est un dictionnaire `nom -> Symbol`, avec une chaîne de portées :

- `declare(nom, symbole)` : ajoute un nom dans cette portée ;
- `get(nom)` : cherche dans cette portée puis dans les portées englobantes ; `null` si absent.

- `getLocal(nom)` : cherche **seulement** dans cette portée (pour repérer un doublon) ;
- `openContext()` : ouvre une portée à l'intérieur de celle-ci.

Un `Symbol` a un nom, un genre, un type, et dit s'il est modifiable. Une méthode a en plus une signature.

| Portée | Contient | Genres |
|---|---|---|
| globale | les agents | `"agent"` |
| agent | ses champs et ses méthodes | `"field"`, `"method"` |
| méthode | ses paramètres | `"param"` |
| bloc `{ ... }` | ses variables | `"local"` |

`get` part du bloc et remonte. Une variable locale est donc trouvée **avant** un champ du même nom : elle le
masque. Pour atteindre quand même le champ, on écrit `this.x`, qui cherche directement dans la portée de l'agent.

## 3. Les deux passes

```java
// Passe 1 : déclarer tous les agents (détecte les doublons)
for (AgentNode agent : program.agents()) { ... global.declare(...) ... }

// Passe 2 : vérifier le contenu de chaque agent
for (AgentNode agent : program.agents()) { checkAgent(agent, global); }
```

Pourquoi deux passes ? Pour qu'un agent puisse en créer un autre qui est déclaré **plus bas** dans
le fichier. Si on vérifiait en lisant une seule fois de haut en bas, `ChildAgent` serait inconnu au
moment du `spawn` dans `ParentAgent`.

## 4. `checkAgent` : deux passes dans chaque agent

```java
checkInitialize(agent);             // MEMBRE 3 : au plus un on Initialize
checkDestroy(agent);                // MEMBRE 4 : au plus un on Destroy
declareMembers(agent, agentScope);  // MEMBRE 1, passe A : méthodes, puis champs
for (SyntaxTree.Node member : agent.members()) { ... }   // passe B : chaque corps, avec checkBlock
```

La passe A déclare les méthodes d'abord : `f()` peut ainsi appeler `g()` écrite plus bas. C'est la même idée que les
deux passes sur les agents.

`checkBlock` ouvre une portée, puis `checkStatement` envoie chaque instruction vers la méthode de son
propriétaire :

| Méthode | Membre | Règle | Codes d'erreur |
|---|---|---|---|
| `checkInitialize`, `checkDestroy` | 3, 4 | au plus **un** handler de chaque sorte par agent | `DUPLICATE_HANDLER` |
| `checkSpawn` | 2 | `spawn(typeof(X))` vise un agent déclaré | `UNKNOWN_AGENT_TYPE` |
| `checkVarDecl`, `checkAssign`, `checkMethod` | 1 | nom unique, type compatible, `val` non modifié, `return` sur tous les chemins | `DUPLICATE_DECLARATION`, `TYPE_MISMATCH`, `IMMUTABLE_ASSIGNMENT`, `UNSUPPORTED_FEATURE` |
| `resolveName`, `resolveField` | 1, 2 | le nom (ou `this.x`) existe | `UNKNOWN_SYMBOL` |
| `checkCall`, `checkReturn` | 2 | méthode connue, bons arguments, bon type renvoyé | `UNKNOWN_SYMBOL`, `WRONG_ARGUMENT_COUNT`, `TYPE_MISMATCH` |
| `checkIf`, `checkWhile` | 3 | la condition est un `boolean` | `TYPE_MISMATCH` |
| `typeOfListSetCall`, `typeOfNew` | 3 | opérations permises sur `List` et `Set` | `UNSUPPORTED_FEATURE`, `TYPE_MISMATCH` |
| `typeOfMapCall`, `checkImport` | 4 | opérations permises sur les maps, imports connus | `UNSUPPORTED_FEATURE`, `TYPE_MISMATCH` |

Forme générale pour compter (`checkInitialize`, Java 11 : `instanceof` puis cast) :

```java
boolean found = false;
for (SyntaxTree.Node member : agent.members()) {
    if (member instanceof SyntaxTree.InitializeNode) {
        SyntaxTree.InitializeNode init = (SyntaxTree.InitializeNode) member;
        if (found) {
            diag.report(Diagnostics.Code.DUPLICATE_HANDLER, init.line(), init.column(),
                    "on Initialize est déclaré plusieurs fois dans l'agent " + agent.name());
        } else {
            found = true;
        }
    }
}
```

## 5. Calculer le type d'une expression : `typeOf`

`typeOf` calcule le type **de bas en haut** : d'abord les feuilles, puis l'opérateur. Pour `count + 1 < 3` :

```text
<  : boolean          (deux nombres)
├── +  : int          (int + int)
│   ├── count : int   (type du symbole)
│   └── 1 : int
└── 3 : int
```

- Le résultat est noté dans `TypeInfo`. Le générateur s'en sert pour écrire `append` (liste) ou `add` (ensemble),
  `int(a / b)` ou `a / b`, `self.x` ou `x`.
- `typeOf` renvoie `null` quand une erreur a déjà été signalée : on évite ainsi une cascade d'erreurs.
- `void` (retour de `add`, de `put` ou d'une méthode sans type de retour) n'est pas une valeur : `requireValue` le refuse.
- Les règles de compatibilité sont **toutes** dans `Types.isAssignable`.

## 6. Règle de conduite

Chaque vérification est dans **sa** méthode privée (`checkInitialize`, `checkIf`, `checkCall`...),
appelée depuis `checkAgent` ou `checkStatement`. Ainsi, deux membres ne modifient jamais les mêmes
lignes, et Git ne signale pas de conflit.

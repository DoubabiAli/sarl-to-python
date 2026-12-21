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

Au niveau 1 il n'y a qu'une portée globale : elle contient les **noms des agents** (genre `"agent"`).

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

## 4. `checkAgent` : une ligne par membre

```java
private void checkAgent(SyntaxTree.AgentNode agent, SymbolTable global) {
    checkInitialize(agent);       // MEMBRE 3
    checkDestroy(agent);          // MEMBRE 4
    // MEMBRE 2 : pour chaque instruction des handlers Initialize et Destroy : checkSpawn(instruction, global)
    for (SyntaxTree.Node member : agent.members()) { ... checkSpawn(statement, global); ... }
}
```

| Méthode | Membre | Règle | Code d'erreur |
|---|---|---|---|
| `checkInitialize` | 3 | au plus **un** `on Initialize` par agent | `DUPLICATE_HANDLER` |
| `checkDestroy` | 4 | au plus **un** `on Destroy` par agent | `DUPLICATE_HANDLER` |
| `checkSpawn(statement, global)` | 2 | dans chaque corps de handler, `spawn(typeof(X))` doit viser un agent déclaré : `global.get("X")` | `UNKNOWN_AGENT_TYPE` |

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

Pour `spawn`, la boucle de `checkAgent` parcourt les instructions de chaque `InitializeNode` et
`DestroyNode` ; `checkSpawn` regarde si l'instruction est un `SpawnStatement` et cherche
`spawn.agentType()` dans la table globale.

## 5. Règle de conduite

Chaque vérification est dans **sa** méthode privée (`checkInitialize`, `checkDestroy`, `checkSpawn`),
appelée depuis `checkAgent`. Ainsi, deux membres ne modifient jamais les mêmes
lignes, et Git ne signale pas de conflit.

# README Membre 1 : les agents (base du projet)

**Statut : fait.** `agent Nom { ... }` est reconnu et traduit en `class Nom(Agent):`. Le Membre 1 est
aussi la personne de référence sur la base commune (pipeline, arbre, `Diagnostics`, runtime de base).

```sarl
agent StudentAgent {}
```

devient

```python
# Genere par le transpileur SARL -> Python. Ne pas modifier a la main.
from sarl_runtime import Agent


class StudentAgent(Agent):
    pass
```

---

## 1. Ce qui a été écrit

| Fichier | Méthode | Rôle |
|---|---|---|
| `Parser.java` | `parse()`, `parseAgent()` | lit `agent Nom { ... }`, plusieurs agents par fichier, erreurs avec position |
| `SyntaxTree.java` | `ProgramNode`, `AgentNode` | l'arbre d'un fichier et d'un agent (membres dans l'ordre) |
| `PythonGenerator.java` | `generate()`, `generateAgent()` | écrit l'import, `class Nom(Agent):`, ou `pass` si l'agent est vide |
| `Semantic.java` | `analyze()` (passe 1) | refuse deux agents du même nom (`DUPLICATE_DECLARATION`) |
| `runtime/sarl_runtime.py` | `Agent`, `AgentState` | le contrat commun : `id`, `parent_id`, `state`, `runtime`, `info` |
| `AgentTest.java` | 9 tests | agents vides, import, plusieurs agents, erreurs, doublons, reprise après erreur |
| `runtime/test_sarl_runtime.py` | 3 tests | contrat de la classe `Agent` |

## 2. Les règles

| SARL | Résultat |
|---|---|
| `agent A {}` | `class A(Agent):` puis `pass` |
| `agent A {} agent B {}` | deux classes distinctes |
| `agent {}` | `MISSING_IDENTIFIER`, avec ligne et colonne |
| `agent A {` | `MISSING_BRACE` |
| `agent A { var x = 1 }` | `UNSUPPORTED_FEATURE` (membre non supporté, jamais ignoré en silence) |
| `event Ping` au niveau du fichier | `UNSUPPORTED_FEATURE` |
| `agent A {} agent A {}` | `DUPLICATE_DECLARATION` |

Décisions du groupe (prises et appliquées) : (1) `class A(Agent):` avec `from sarl_runtime import Agent`
en tête ; (2) le texte généré est testé en Java, le comportement exécuté en Python dans `runtime/`.

## 3. Les tests

```bash
mvn test -Dtest=AgentTest
python -m unittest discover -s runtime -p "test_sarl_runtime.py"
```

## 4. Questions pour vérifier que tu maîtrises ton code (entraîne-toi pour l'oral)

1. Explique le pipeline complet sur un exemple.
2. Pourquoi y a-t-il deux passes dans `Semantic.analyze` ?
3. Que fait le mode panique du Parser, et pourquoi `synchronize` saute-t-il les blocs `{ ... }` ?
4. Pourquoi le `PythonGenerator` ne lit-il jamais de tokens ?
5. Pourquoi l'agent vide donne-t-il `pass` ?
6. Pourquoi les nœuds de `SyntaxTree.java` sont-ils des classes et pas des `record` ? (Java 11.)

# Niveau 4, Membre 4 (Nouhaila) : `capacity`, `skill` et `setSkill`

Lis d'abord `NIVEAU4_CONTRAT.md`. Branche : `membre4-capacity-skill`, créée depuis `main` après la fusion du squelette.
Temps estimé : 6 à 7 h. **Pull Request ouverte mardi 5 janvier au soir.** Ta partie ne dépend d'aucune autre.

IA : fiche rédigée avec l'aide de Claude.

## L'idée

Une **capacité** dit *ce que* l'agent sait faire (une liste de fonctions, comme une interface Java). Un **skill** dit
*comment* il le fait (comme une classe qui implémente l'interface).

```sarl
capacity Calc {
    def add(a : int, b : int) : int
}
skill BasicCalc implements Calc {
    def add(a : int, b : int) : int {
        return a + b
    }
}
agent A {
    uses Calc
    on Initialize {
        setSkill(new BasicCalc())
        var r = add(1, 2)
    }
}
```

devient

```python
class BasicCalc(Skill):
    capacity = "Calc"

    def add(self, a, b):
        return a + b


class A(Agent):
    def on_initialize(self, occurrence):
        self.set_skill(BasicCalc())
        r = self.get_skill("Calc").add(1, 2)
```

## À écrire, dans cet ordre

**Étape 1 : déclarations (2 h 30)**

| Fichier | Méthode | À faire |
|---|---|---|
| `Parser` | `parseCapacity()` | des signatures `def` **sans corps**. Sépare `parseMethod()` en deux (en-tête, puis corps) et préviens le Membre 1 |
| `Parser` | `parseSkill()` | `skill Nom implements Capacite { def ... }`. Un champ `var` / `val` : `UNSUPPORTED_FEATURE` |
| `Semantic` | `declareCapacity`, `declareSkill` | noms uniques, remplir `capacities` et `skills` |
| `Semantic` | `checkSkill` | la capacité existe ; toutes ses fonctions sont écrites avec les mêmes types (sinon `MISSING_IMPLEMENTATION`) ; vérifier chaque corps avec `checkMethod` |
| `PythonGenerator` | `generateSkill` | la classe, `capacity = "..."`, puis `generateMethod` pour chaque fonction |

**Étape 2 : utilisation (2 h 30)**

| Fichier | Méthode | À faire |
|---|---|---|
| `Semantic` | `checkUses` | remplace `checkCapacity` du Parser : une capacité est connue si elle est intégrée (`Lifecycle`, `Logging`, `DefaultContextInteractions`) ou déclarée. Sinon `UNSUPPORTED_FEATURE`, comme avant |
| `Parser`, `Semantic`, `PythonGenerator` | `parseSetSkill`, `checkSetSkill`, `generateSetSkill` | `setSkill(new BasicCalc())` ; skill inconnu : `UNKNOWN_SYMBOL` |
| `Semantic` | `checkCapacityCall` | quand `checkCall` (Membre 2) ne trouve pas la méthode dans l'agent, chercher dans les capacités de ses `uses`. Noter `info.setKind(call, "capacity:Calc")` |
| `PythonGenerator` | `generateCapacityCall` | lire ce genre et écrire `self.get_skill("Calc").add(1, 2)` |

**Étape 3 : runtime (1 h).** Dans `sarl_runtime.py`, une classe `Skill` (avec `info`), et dans `Agent` les méthodes
`set_skill(skill)` et `get_skill(nom)`. Aucun skill installé : une erreur claire.

**Pièges**

- Le corps d'un skill s'exécute dans le skill, pas dans l'agent. `emit`, `spawn`, `killMe` et `setSkill` y sont donc
  refusés : `UNSUPPORTED_FEATURE`. `info` est accepté.
- Avant `checkMethod`, `agentMembers` doit désigner la portée du skill, avec ses fonctions déclarées.
- Dans `PythonGenerator`, ajoute `set_skill` et `get_skill` à `AGENT_MEMBERS` : un champ du même nom les écraserait.
- La même fonction dans deux capacités utilisées par l'agent : ambigu, donc `UNSUPPORTED_FEATURE`.

## Si tu manques de temps

Livre l'étape 1 seule : `capacity` et `skill` sont déjà reconnus, vérifiés et traduits. L'étape 2 reste alors en
`UNSUPPORTED_FEATURE`, et on l'écrit dans les limites. Préviens le groupe **mardi**, pas mercredi.

## Tests (`CapacitySkillTest.java`)

| Cas | Attendu |
|---|---|
| l'exemple ci-dessus | le Python ci-dessus |
| capacité seule | aucune ligne Python |
| skill sans une des fonctions, ou avec d'autres types | `MISSING_IMPLEMENTATION` |
| `skill S implements Inconnue` ; `setSkill(new Inconnu())` | `UNKNOWN_SYMBOL` |
| `uses Inconnue` | `UNSUPPORTED_FEATURE` |
| `add(1, 2)` sans `uses Calc` | `UNKNOWN_SYMBOL` |
| `add(1)` ; `add("a", 1)` | `WRONG_ARGUMENT_COUNT` ; `TYPE_MISMATCH` |
| une fonction avec un corps dans la capacité | `SYNTAX_ERROR` |
| champ dans un skill ; `emit` dans un skill | `UNSUPPORTED_FEATURE` |
| l'agent a aussi une méthode `add` | c'est la méthode de l'agent qui est appelée |

## Questions possibles à l'oral

- Quelle différence entre une capacité et un skill ?
- Pourquoi la capacité ne produit-elle aucune ligne Python ?
- Comment le générateur sait-il que `add(1, 2)` n'est pas une méthode de l'agent ?

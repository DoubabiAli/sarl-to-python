# Niveau 4, Membre 4 (Nouhaila) : `capacity`, `skill` et `setSkill`

**Ta mission** : donner à un agent une compétence écrite ailleurs. Une **capacité** dit *ce que* l'agent sait faire
(comme une interface Java). Un **skill** dit *comment* il le fait (comme une classe qui l'implémente).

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

doit devenir

```python
from sarl_runtime import Agent, Skill


class BasicCalc(Skill):
    capacity = "Calc"

    def add(self, a, b):
        return a + b


class A(Agent):
    def on_initialize(self, occurrence):
        self.set_skill(BasicCalc())
        r = self.get_skill("Calc").add(1, 2)
```

Temps estimé : 6 à 7 h. **Pull Request ouverte mardi 5 janvier au soir.** Ta partie ne dépend d'aucune autre : dès que le
squelette est là, tu peux tout tester seule.

**Lis d'abord `NIVEAU4_CONTRAT.md`** (sous-ensemble, nœuds, règles du Python). IA : fiche rédigée avec l'aide de Claude.

---

## Étape 0 : préparer ton poste (15 min)

Attends que le squelette du Membre 3 soit dans `main` (samedi midi), puis :

```bash
git checkout main
git pull
git checkout -b membre4-capacity-skill
```

Dans IntelliJ, panneau Maven : `clean`, puis `test`. Tout doit être vert avant de commencer.

## Étape 1 : le Parser (1 h 30)

**Une fonction de capacité n'a pas de corps.** Coupe donc `parseMethod()` en deux et préviens le Membre 1, car cette
méthode est à lui :

```java
private SyntaxTree.MethodDecl parseMethod() {
    SyntaxTree.MethodDecl header = parseMethodHeader();
    return new SyntaxTree.MethodDecl(header.name(), header.params(), header.returnType(), parseBlock(),
            header.line(), header.column());
}
```

`parseMethodHeader()` contient l'ancien code, sans la lecture du bloc : elle renvoie un `MethodDecl` au corps vide.

| Méthode | À faire |
|---|---|
| `parseCapacity()` | `capacity Nom {`, des `parseMethodHeader()` tant qu'on voit `def`, puis `}`. Une accolade juste après une fonction : `SYNTAX_ERROR` (« pas de corps dans une capacité ») |
| `parseSkill()` | `skill Nom implements Capacite {`, des `parseMethod()`, puis `}`. Autre chose que `def` : `UNSUPPORTED_FEATURE` |
| `parseSetSkill()` | `setSkill ( new Nom() )`. Autre chose qu'un `new`, ou une virgule ensuite : `UNSUPPORTED_FEATURE` |

Dans chaque boucle, teste aussi `EOF` : une accolade oubliée ne doit pas créer une boucle sans fin.

## Étape 2 : déclarer et vérifier (1 h 30)

- `declareCapacity` : `declareGlobal(nom, "capacity", nœud)` ; s'il renvoie `true`, vérifie les fonctions avec
  `declareMethod` dans une nouvelle portée, puis remplis `capacities`.
- `declareSkill` : pareil avec `"skill"`, puis remplis `skills`.
- `checkSkill` :
  1. ouvre une portée et déclare chaque fonction du skill avec `declareMethod` ;
  2. la capacité existe, sinon `UNKNOWN_SYMBOL` ;
  3. chaque fonction de la capacité est écrite avec les mêmes types, sinon `MISSING_IMPLEMENTATION` ;
  4. `agentMembers = cette portée`, puis `checkMethod` sur chaque fonction.

Pour le point 3, transforme chaque fonction en texte et compare les textes :

```java
private static String signature(SyntaxTree.MethodDecl method) {
    StringBuilder text = new StringBuilder(method.name() + "(");
    for (SyntaxTree.Param param : method.params()) text.append(param.type()).append(";");
    return text.append(") : ").append(method.returnType() == null ? "void" : method.returnType()).toString();
}
```

**Dans un skill, `emit`, `spawn`, `killMe` et `setSkill` sont refusés** (`UNSUPPORTED_FEATURE`) : ces instructions
s'adressent à l'agent, or le code s'exécute dans le skill. Utilise un attribut `inSkill`, à `true` pendant `checkSkill`, et
teste-le au début de `checkStatement`. `info` reste accepté.

## Étape 3 : utiliser la capacité (1 h 30)

- `checkUses` : pour chaque nom, une capacité déclarée s'ajoute à la liste `usedCapacities` ; `Lifecycle`, `Logging` et
  `DefaultContextInteractions` sont acceptés ; sinon `UNSUPPORTED_FEATURE`. Vide `usedCapacities` au début de chaque agent
  **et** de chaque skill. Supprime ensuite `checkCapacity` du Parser : au moment du Parser, on ne connaît pas encore les
  capacités du fichier.
- `checkSetSkill` : le skill existe (`UNKNOWN_SYMBOL`), et il est créé sans argument (`WRONG_ARGUMENT_COUNT`).
- `checkCapacityCall` : dans `checkCall` (Membre 2), quand la méthode n'est pas dans l'agent, cherche-la dans
  `usedCapacities`. Si tu la trouves, renvoie un `Symbol` avec sa signature : `checkCall` vérifie alors les arguments
  comme d'habitude. Note l'origine pour le générateur :

```java
info.setKind(call, "capacity:" + nomDeLaCapacite);
```

Attention : `checkCall` écrit déjà `info.setKind(call, "method")` juste après. Ne le fais que si la méthode vient de
l'agent, sinon ton information est effacée.

La même fonction dans deux capacités utilisées : `UNSUPPORTED_FEATURE`, car on ne sait pas laquelle appeler.

## Étape 4 : le Générateur et le runtime (1 h)

| Méthode | Python |
|---|---|
| `generateSkill` | `class Nom(Skill):`, `capacity = "Calc"`, puis `generateMethod` pour chaque fonction, avec une ligne vide avant |
| `generateSetSkill` | `self.set_skill(Nom())` |
| `generateCapacityCall` | `self.get_skill("Calc").add(...)`, quand `info.kindOf(call)` commence par `capacity:` |

Ajoute `set_skill` et `get_skill` à `AGENT_MEMBERS` : sinon une méthode SARL du même nom les remplacerait.

Dans `runtime/sarl_runtime.py` :

```python
class Skill:
    """Classe de base des skills générés. capacity : le nom de la capacité implémentée."""
    capacity = None

    def info(self, message):
        print(message)
```

et dans la classe `Agent` : un dictionnaire `self.skills = {}` créé dans `__init__`, `set_skill(skill)` qui range le skill
sous `skill.capacity`, et `get_skill(name)` qui le rend ou lève une erreur claire. Ajoute donc aussi `skills` à
`AGENT_MEMBERS`.

## Étape 5 : les tests, `CapacitySkillTest.java` (1 h)

| Test | SARL | Ce qu'on vérifie |
|---|---|---|
| exemple complet | celui du haut | le Python du haut |
| capacité seule | `capacity C { def f() } agent A { }` | aucune ligne Python pour `C` |
| fonction manquante | `capacity C { def f() } skill S implements C { }` | `MISSING_IMPLEMENTATION` |
| autre type | `f(a : int)` dans la capacité, `f(a : String)` dans le skill | `MISSING_IMPLEMENTATION` |
| capacité inconnue | `skill S implements Zut { }` | `UNKNOWN_SYMBOL` |
| skill inconnu | `setSkill(new Zut())` | `UNKNOWN_SYMBOL` |
| `uses` inconnu | `uses Zut` | `UNSUPPORTED_FEATURE` |
| `uses` oublié | `add(1, 2)` sans `uses Calc` | `UNKNOWN_SYMBOL` |
| arguments | `add(1)` ; `add("a", 1)` | `WRONG_ARGUMENT_COUNT` ; `TYPE_MISMATCH` |
| corps dans la capacité | `capacity C { def f() { } }` | `SYNTAX_ERROR` |
| champ dans un skill | `skill S implements C { var x = 1 }` | `UNSUPPORTED_FEATURE` |
| instruction d'agent | `killMe` dans une fonction d'un skill | `UNSUPPORTED_FEATURE` |
| priorité | l'agent a aussi une méthode `add` | `self.add(1, 2)` |
| ambigu | `add` dans deux capacités utilisées | `UNSUPPORTED_FEATURE` |

## Étape 6 : envoyer (30 min)

Ajoute tes lignes dans `GRAMMAIRE.md`, `ARBRE.md`, `GENERATEUR.md` et `NIVEAU2_LIMITES.md`, puis :

```bash
git add .
git commit -m "Membre 4 niveau 4 : capacites et skills"
git push -u origin membre4-capacity-skill
```

Ouvre la Pull Request vers `main`. Le Membre 3 la relit ; toi, tu relis celle du Membre 1.

## Si tu manques de temps

Livre les étapes 1 et 2, plus `generateSkill` : `capacity` et `skill` sont alors reconnus, vérifiés et traduits. L'étape 3
reste en `UNSUPPORTED_FEATURE`, et on l'écrit dans les limites. Préviens le groupe **mardi**, pas mercredi.

## Checklist de fin

- [ ] capacités et skills reconnus, vérifiés, traduits
- [ ] `uses`, `setSkill` et l'appel d'une fonction de capacité marchent
- [ ] `CapacitySkillTest` vert, et tout `mvn clean test` aussi ; tests Python verts
- [ ] commentaires `// IA :` présents
- [ ] je sais expliquer chaque ligne, y compris les maps et les imports

## Questions pour l'oral

1. Quelle différence entre une capacité et un skill ?
2. Pourquoi la capacité ne produit-elle aucune ligne Python ?
3. Comment le générateur sait-il que `add(1, 2)` n'est pas une méthode de l'agent ?
4. Que se passe-t-il à l'exécution si on oublie `setSkill` ?
5. Pourquoi vérifier `uses` dans le Semantic, et plus dans le Parser ?
6. Pourquoi les imports ne produisent-ils aucune ligne Python ?

## Si tu es bloquée

- Affiche les erreurs : `System.out.println(Transpiler.transpile("...").errors());`
- `NullPointerException` dans `checkSkill` : `agentMembers` n'est pas la portée du skill.
- `self.add(...)` au lieu de `self.get_skill(...)` : ton `setKind` a été effacé (étape 3).

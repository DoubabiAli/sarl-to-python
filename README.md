# SARL vers Python : un transpileur en Java

Projet de groupe : un transpileur **SARL vers Python**, écrit en **Java 11**.

> **Tu débutes ? Lis ce fichier en entier, puis ouvre le README de ton membre dans
> `docs/membres/`.**

## 1. C'est quoi ce projet ?

On écrit un programme **Java** qui lit un fichier écrit en **SARL** (un langage pour programmer des
agents) et qui écrit le **même programme en Python**. Un programme qui traduit un langage vers un
autre s'appelle un **transpileur**. C'est comme traduire une phrase d'une langue vers une autre.

Exemple. Entrée (SARL) :

```sarl
agent StudentAgent {
    on Initialize {
        info("Agent started")
    }
    on Destroy {
        info("Agent stopped")
    }
}
```

Sortie (Python) :

```python
# Genere par le transpileur SARL -> Python. Ne pas modifier a la main.
from sarl_runtime import Agent


class StudentAgent(Agent):
    def on_initialize(self, occurrence):
        self.info("Agent started")

    def on_destroy(self, occurrence):
        self.info("Agent stopped")
```

Vocabulaire SARL utilisé ici :
- un **agent** est un objet autonome (comme une classe) ;
- `on Initialize { ... }` est le code exécuté **quand l'agent démarre** ;
- `on Destroy { ... }` est le code exécuté **quand l'agent s'arrête** ;
- `info("...")` affiche un message ;
- `uses Lifecycle` déclare que l'agent utilise la capacité de cycle de vie ;
- `spawn(typeof(Autre), args...)` crée un autre agent ; `killMe` arrête l'agent lui-même.

## 2. Comment ça marche : quatre étapes

Pour traduire « Le chat mange la souris » vers l'anglais, un humain découpe les mots, vérifie la
grammaire, vérifie le sens, puis écrit la traduction. Notre programme fait pareil :

```text
texte SARL
   |
   v
 Lexer ---------> découpe le texte en mots appelés TOKENS          (Lexer.java)
   |
   v
 Parser --------> vérifie la grammaire, construit un ARBRE          (Parser.java)
   |
   v
 Semantic ------> vérifie le sens (pas de doublons...)              (Semantic.java)
   |
   v
 PythonGenerator > parcourt l'arbre et écrit le Python              (PythonGenerator.java)
   |
   v
fichier .py
```

Que devient `agent A { on Initialize { info("hi") } }` ?

| Étape | Résultat |
|---|---|
| Lexer | `<agent> <ID,A> <{> <on> <Initialize> <{> <info> <(> <STRING,hi> <)> <}> <}>` |
| Parser | un arbre : `AgentNode "A"` qui contient `InitializeNode` qui contient `InfoStatement "hi"` |
| Semantic | vérifie, par exemple, qu'il n'y a pas deux `on Initialize` dans l'agent |
| Générateur | `class A(Agent):` puis `def on_initialize(self, occurrence):` puis `self.info("hi")` |

Si une étape trouve une erreur, elle la note avec sa **ligne et sa colonne** (`Diagnostics.java`).
À la fin, le programme affiche toutes les erreurs et n'écrit pas de fichier Python.

## 3. Les fichiers du projet

```text
pom.xml                  configuration Maven (Java 11, JUnit 5)
src/main/java/           le transpileur : tous les fichiers Java ici, sans package
src/test/java/           les tests JUnit
runtime/                 le petit runtime Python (facultatif) et ses tests
examples/                des fichiers SARL pour essayer
docs/                    toute la documentation
docs/membres/            une fiche par membre, et le contrat du niveau 2
```

| Fichier Java | Rôle | Qui le modifie |
|---|---|---|
| `Tag.java` | la liste des types de tokens (`AGENT`, `ID`, `LBRACE`...) | personne |
| `Token.java` | un token : type + texte + ligne + colonne | personne |
| `Lexer.java` | découpe le texte en tokens | commun |
| `SyntaxTree.java` | les classes de l'arbre : **le contrat commun** | on prévient les autres avant de le changer |
| `Parser.java` | une méthode par règle de grammaire, construit l'arbre | chacun dans ses méthodes |
| `Semantic.java`, `SymbolTable.java` | les vérifications de sens | chacun dans sa zone |
| `PythonGenerator.java` | arbre vers texte Python | chacun dans ses méthodes |
| `Diagnostics.java` | la liste des erreurs, avec leurs codes | commun |
| `Transpiler.java` | le `main` qui relie les 4 étapes | personne |

## 4. Prérequis, lancer, tester

- **JDK 11** et **IntelliJ IDEA** (ou Maven 3.6+ en ligne de commande). Le code est écrit en Java 11
  (`maven.compiler.release` = 11) : pas de `record`, pas de `instanceof Type nom`, pas de `switch` avec `->`.
- Ouvrir le dossier dans IntelliJ : *File > Open*, choisir le dossier du projet (celui qui contient
  `pom.xml`), accepter « Open as Project ». IntelliJ charge Maven tout seul. Vérifier *File > Project
  Structure > SDK* : un JDK 11.
- **Python 3** seulement pour le runtime (facultatif).

**Lancer les tests** : dans IntelliJ, clic sur le triangle vert à gauche d'une classe de test
(par exemple `AgentTest`) ; ou en ligne de commande : `mvn test`.

**Lancer le transpileur sur un fichier SARL** :

```bash
mvn -q compile exec:java -Dexec.mainClass=Transpiler -Dexec.args="examples/InitDestroy.sarl generated"
```

Le résultat est écrit dans `generated/InitDestroy.py`. Dans IntelliJ : ouvrir `Transpiler.java`,
cliquer sur le triangle vert à côté de `main`, *Run*, puis *Modify Run Configuration* et écrire dans
*Program arguments* : `examples/InitDestroy.sarl generated`.

**Exécuter le Python généré** (facultatif, le professeur n'exige que la transpilation) :

```bash
python runtime/run.py generated/Integration.py ParentAgent
python -m unittest discover -s runtime          # les 21 tests Python du runtime
```

## 5. Où en est-on ?

**Le niveau 1 est terminé.** Toutes les parties sont implémentées et testées (55 tests Java dont 13 tests du Lexer du niveau 2, 21 tests
Python), et `examples/Integration.sarl` se transpile puis s'exécute.

| Membre | Fonctionnalité | État | Fiche |
|---|---|---|---|
| 1 | Agents (`agent A { }`), base du projet, classe `Agent` du runtime | **fait** | `docs/membres/README_MEMBRE_1.md` |
| 2 | `uses Lifecycle`, `spawn(typeof(X), args...)`, création d'agent dans le runtime | **fait** | `docs/membres/README_MEMBRE_2.md` |
| 3 | `on Initialize`, démarrage automatique dans le runtime | **fait** | `docs/membres/README_MEMBRE_3.md` |
| 4 | `on Destroy` (garde `[true]` / `[false]`), `killMe`, arrêt propre dans le runtime | **fait** | `docs/membres/README_MEMBRE_4.md` |

Exemples (`examples/`) : `Empty.sarl`, `TwoAgents.sarl`, `InitDestroy.sarl`, `Integration.sarl`
(les 4 membres), `KillMe.sarl` (garde et `killMe`). Tous se transpilent sans erreur.

**Suite : niveaux 2 + 3** (`var`/`val`, `def`, `if`/`while`, expressions, collections, imports). Le contrat
commun et les fiches sont dans `docs/membres/NIVEAU2_CONTRAT.md` et `NIVEAU2_MEMBRE_1.md` à `_4.md`.
Terminés et fusionnés dans `main` le 31/12 (131 tests Java). `examples/Counter.sarl` utilise les quatre parties.

**Dernier niveau : niveau 4** (`event`, `on Ping`, `emit`, `capacity`, `skill`), à finir pour le 8 janvier. Répartition, planning
et décisions : `docs/membres/NIVEAU4_CONTRAT.md`, puis une fiche par membre (`NIVEAU4_MEMBRE_1.md` à `_4.md`).

### Décisions du groupe

1. **Classe de base : `class A(Agent):`.** Le fichier généré commence par `from sarl_runtime import Agent`.
2. **Tests.** Les tests Java vérifient le **texte généré**. Le comportement exécuté (démarrage, paramètres
   dans l'ordre, UUID du parent, Destroy une seule fois, arrêt idempotent) est testé en Python dans
   `runtime/` : `python -m unittest discover -s runtime`.
3. **Java 11** pour tout le projet.
4. **`spawn`** : seule la forme `spawn(typeof(Agent), arguments...)` est supportée ; les arguments arrivent
   dans `occurrence.parameters`, pas dans le constructeur Python.
5. **Garde de `on Destroy`** : seulement `[true]` et `[false]` au niveau 1 (une autre garde donne
   `UNSUPPORTED_FEATURE`). `on Initialize` n'accepte pas de garde.
6. **`uses` facultatif** pour `info`, `spawn` et `killMe` (simplification par rapport au vrai SARL).

## 6. Par où commencer ? L'ordre de lecture

1. Ce README.
2. **La fiche de ton membre** (`docs/membres/README_MEMBRE_n.md`) : ce qui est fait et les questions pour l'oral.
3. `docs/EXPLICATION.md` : le pipeline expliqué.
4. `docs/GRAMMAIRE.md` : les règles du langage accepté.
5. `docs/NIVEAU2_LIMITES.md` : ce qui n'est pas supporté, avec l'erreur produite. Puis `docs/ARBRE.md`, `docs/PARSER.md`, `docs/GENERATEUR.md`, `docs/SEMANTIC.md` : chaque étape du code.
6. `docs/LEXER.md` et `docs/TABLE_LL1.md` : le lexer et le parser avec la méthode classique de la compilation
   (regex, NFA, DFA, FIRST, FOLLOW, table LL(1)). Utile pour comprendre la théorie derrière le projet.
7. `docs/GUIDE_MEMBRES.md` : la vue d'ensemble de qui a fait quoi.
8. `docs/membres/NIVEAU2_CONTRAT.md` : les décisions du niveau 2 ; `NIVEAU4_CONTRAT.md` : la suite du projet.
9. `docs/PRESENTATION.md` : le plan de l'oral, la démonstration et les questions probables.

## 7. Comment travailler en groupe (Git)

Chacun travaille sur **sa branche**, pour ne pas écraser le travail des autres :

```bash
git clone <adresse-du-depot>
git checkout -b membre3-if-while          # ta branche (adapter le nom)
# ... tu modifies tes méthodes, tu lances les tests ...
git add .
git commit -m "Membre 3 : if et while (parser, generateur, semantic, tests)"
git push -u origin membre3-if-while
```

Puis, sur GitHub, ouvrir une *Pull Request* vers `main`. Un autre membre relit avant de fusionner.

Pour éviter les conflits :
- ne modifie que **tes** méthodes (elles portent la mention `MEMBRE n` ou `TODO Membre n`) ;
- dans `Semantic.java`, écris ta vérification dans **ta propre méthode** (`checkInitialize`, `checkSpawn`...)
  et ajoute **une seule ligne** dans `checkAgent` ;
- ne change pas `SyntaxTree.java` sans prévenir le groupe.

## 8. Règles du groupe

- **IA** : la règle du groupe est d'ajouter un commentaire `// IA : ...` à chaque endroit où une IA a servi. Chacun doit
  **comprendre et pouvoir expliquer** chaque ligne qu'il pousse : on pose des questions sur tout le
  code en revue de code.
- Un test par comportement ; un test qui échoue se corrige avant de pousser.
- Les messages d'erreur donnent toujours la **ligne et la colonne**.
- On n'ignore jamais un morceau de code qu'on ne sait pas traduire : on signale
  `UNSUPPORTED_FEATURE`.

## 9. Mini-glossaire

| Mot | Sens |
|---|---|
| token | un « mot » découpé par le Lexer (`<ID,A>`, `<{>`...) |
| lexème | le texte exact du token (`A`) |
| grammaire | les règles qui disent comment assembler les tokens |
| Parser | vérifie la grammaire et construit l'arbre |
| arbre (AST) | des objets Java qui représentent le programme (`AgentNode`...) |
| Semantic | vérifie le sens (noms, doublons) |
| `Diagnostics` | la liste des erreurs trouvées |
| NFA / DFA | des « plans » à états pour reconnaître un token (voir `docs/LEXER.md`) |
| FIRST / FOLLOW | ce qui peut commencer / suivre une règle (voir `docs/TABLE_LL1.md`) |
| transpileur | un compilateur dont la sortie est du code source (ici Python) |

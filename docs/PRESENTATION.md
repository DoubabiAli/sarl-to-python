# Préparer la présentation

À remplir et à répéter **vendredi 8 janvier**. La durée et la date exactes sont à demander au professeur. Le plan
ci-dessous est prévu pour environ 15 minutes : coupez la partie 4 si vous avez moins de temps.

IA : document rédigé avec l'aide de Claude, à relire par le groupe.

## 1. Le plan et qui parle

| # | Partie | Qui | Durée |
|---|---|---|---|
| 1 | Le sujet : SARL, un agent, un transpileur. Un exemple avant / après | Hamza | 2 min |
| 2 | Le Lexer et le Parser : tokens, grammaire, arbre, mode panique | Nour | 3 min |
| 3 | Le Semantic : portées, types, `TypeInfo` | Hamza | 2 min |
| 4 | Le Générateur : champs dans `__init__`, `elif`, `append` / `add` | Nouhaila | 2 min |
| 5 | Démonstration (§2) | Ali | 4 min |
| 6 | Tests, limites, usage de l'IA | Nouhaila | 2 min |

Chacun parle, mais **chacun peut être interrogé sur tout le projet**.

## 2. La démonstration

À préparer avant : projet ouvert dans IntelliJ, `mvn clean test` déjà vert, police agrandie.

1. **Un cas qui marche.** Montrer `examples/PingPong.sarl`, le transpiler, montrer le Python :

   ```bash
   mvn -q compile exec:java -Dexec.mainClass=Transpiler -Dexec.args="examples/PingPong.sarl generated"
   ```

2. **L'exécuter** (facultatif dans le sujet) : `ping` et `pong` s'affichent, trois fois chacun.

   ```bash
   python runtime/run.py generated/PingPong.py Sender
   ```

3. **Un cas qui échoue.** Dans une copie du fichier, écrire `emit(new Ping("a"))`. Le transpileur affiche
   `TYPE_MISMATCH` avec la ligne et la colonne, et n'écrit pas de Python.
4. **Les tests.** Lancer `mvn test`.

Plan B, si le niveau 4 n'est pas complet : `examples/Counter.sarl`. Gardez aussi des captures d'écran de chaque étape.

## 3. Les questions probables

| Question | Réponse courte |
|---|---|
| Quel type d'analyse syntaxique ? | descente récursive : une méthode par règle de grammaire |
| La grammaire est-elle LL(1) ? | oui, sauf `return` suivi d'un nom : on choisit toujours la valeur (`TABLE_LL1.md`, §10) |
| Comment gérez-vous les priorités ? | une méthode par niveau, de `\|\|` jusqu'aux valeurs |
| Pourquoi pas de récursivité à gauche ? | la descente récursive bouclerait : on utilise des boucles `while` |
| Que fait le Parser après une erreur ? | mode panique : il saute jusqu'à un token de synchronisation, et peut signaler plusieurs erreurs |
| Pourquoi un arbre, et pas une traduction directe ? | il faut connaître tout le fichier pour vérifier les noms et les types |
| À quoi sert `TypeInfo` ? | le Semantic y note les types ; le Générateur choisit ainsi `append` ou `add`, `self.x` ou `x` |
| Pourquoi Python n'a-t-il pas les types ? | ils sont vérifiés avant, par le transpileur |
| Que se passe-t-il pour du SARL non supporté ? | `UNSUPPORTED_FEATURE`, avec la ligne et la colonne, jamais un oubli silencieux |
| Quelles sont les limites ? | `NIVEAU2_LIMITES.md` : citez-en trois (pas de `for`, un seul handler par événement, pas de lambda) |

Les questions propres à chaque partie sont à la fin de chaque fiche, dans `docs/membres/`.

## 4. L'usage de l'IA

Le sujet l'autorise à deux conditions : le signaler dans le code, et comprendre **et critiquer** ce qu'elle a produit.
Dites-le franchement. Exemples réels du projet à citer :

- le code généré utilisait des `record` : réécrit, car le projet est en Java 11 ;
- `x += 1` donnait `SYNTAX_ERROR` au lieu de `UNSUPPORTED_FEATURE` : corrigé, avec un test ;
- un point que **vous** avez trouvé en relisant votre partie : ........................................

## 5. Checklist

**Jeudi 7**
- [ ] `main` à jour, `mvn clean test` vert chez les quatre membres
- [ ] tous les fichiers de `examples/` se transpilent
- [ ] README et limites à jour ; plus aucun `PROVISOIRE` ni `TODO` dans le code
- [ ] un commentaire `// IA :` partout où une IA a servi

**Vendredi 8**
- [ ] répétition complète, chronométrée
- [ ] chacun explique une méthode écrite par **un autre** membre
- [ ] démonstration testée sur l'ordinateur qui servira le jour J
- [ ] captures d'écran prêtes

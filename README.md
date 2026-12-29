# NovaFairySouls

Des têtes à trouver, chacune avec un défi à réussir. Spigot, Paper et Folia 1.21 et plus, Java 21.

## Installation

Mets `NovaFairySouls-1.0.0.jar` dans `plugins/` et démarre. NovaProfil, PlaceholderAPI et Vault sont facultatifs.

1. Regarde une tête déjà posée, ou place-toi à l'endroit voulu.
2. `/fairysouls create <id> [texture]` : l'éditeur s'ouvre.
3. Règle les défis, limites, conditions et récompenses, puis « Essayer » : rien n'est enregistré ni donné. Le modèle complet est dans `souls/exemple.yml`.

**Texture** : la « Value » d'une tête de minecraft-heads.com, un lien `textures.minecraft.net` ou son code. Elle se change avec `/fairysouls texture <id> <texture>`.

## Configuration en jeu

`/fairysouls admin` ouvre tout : Fairy Souls, réglages généraux, limites, niveaux de difficulté, catégories, questions, récompenses communes, textes et objets des grilles. Chaque clic est enregistré aussitôt. Dans un menu, F remet un réglage à sa valeur par défaut.

## Modes de jeu

`tictactoe`, `connect4`, `rps`, `memory`, `simon`, `reflex`, `speed`, `puzzle`, `lights`, `sudoku` (4, 6 ou 9), `maze`, `guess`, `blocks`, `quiz`, `riddle`, `math`, `sequence`.

Un autre nom est refusé en jeu, et signalé au chargement s'il vient d'un fichier modifié à la main.

## Fichiers

| Fichier | Contenu |
|---|---|
| `config.yml` | stockage, limites par défaut, effets, matériaux des grilles, lignes dans NovaProfil |
| `difficulties.yml` | préréglages de chaque niveau ; tu peux en ajouter |
| `questions.yml` | banques de questions et d'énigmes |
| `categories.yml` | catégories et leurs conditions |
| `messages.yml` | textes, titres, sons, particules |
| `souls/<id>.yml` | une Fairy Soul par fichier |

Changer `storage`, `progress` ou `integrations` demande un redémarrage.

## Commandes (`/fairysouls`, `/fs`)

Joueurs (`novafairysouls.use`) : `menu`, `stats`, `top [valeur]`, `history`, `abandon`.
Valeurs de classement : `collected`, `wins`, `best`, `game:<type>:wins`, `game:<type>:best`, `stat:<nom>`.

Administrateurs (`novafairysouls.admin`) : `admin`, `create`, `edit <id> [chemin valeur]`, `delete <id> confirm`, `place`, `texture`, `list`, `give <joueur> <id> [rewards]`, `redeliver <joueur> <id>`, `reset <joueur> <id|all>`, `stat <joueur> <nom> <valeur>`, `stats <joueur>`, `reload`.

Si le serveur plante pendant une remise de récompenses, les administrateurs sont prévenus et `redeliver` les redonne. `rewards-after-crash: GIVE` le fait tout seul, avec un risque de doublon.

## Placeholders

`%novafairysouls_<valeur>%` : `collected`, `total`, `remaining`, `percentage`, `completed`, `attempts`, `failed`, `best`.
Aussi : `category_<valeur>_<catégorie>`, `has_<id>` (yes/no), `value_<nom>` (par exemple `value_game:maze:wins`).

## NovaProfil

Avec `progress: PROFILE`, chaque profil a sa progression et ses récompenses. L'affichage dans `/profile` demande NovaProfil 1.2.0.

## API

```java
FairySoulsAPI api = Bukkit.getServicesManager().load(FairySoulsAPI.class);
api.getStats(player.getUniqueId());                       // null tant que les données chargent
api.registerChallenge("mon_jeu", (params, random) -> new MonJeu(params));
```

`FairySoulEvent` signale START, SUCCESS, FAIL, COLLECT et CUSTOM (récompense `event`).

## Modules

| Module | Métier | Dépend de Minecraft |
|---|---|---|
| `api` | API publique et contrat d'un défi | non |
| `challenges` | mini-jeux, IA, calculs, questions | non |
| `storage` | YAML, SQLite, MySQL, MariaDB | non |
| `core` | parties, limites, conditions, récompenses, statistiques | non |
| `bukkit` | têtes, menus, commandes, Folia | oui (1.21+) |
| `integrations` | NovaProfil, PlaceholderAPI, Vault | oui |
| `plugin` | jar final et fichiers de configuration | oui |

Les quatre premiers sont en Java 8 : pour viser 1.7 à 1.20, il suffira d'une autre version du module `bukkit`.

## Documentation

PDF complet : `docs/pdf/NovaFairySouls - Documentation complete.pdf`. Les chapitres sont dans `docs/complete/fr`. Pour le reconstruire, avec pandoc et XeLaTeX (MiKTeX) : `python docs/build/build_complete.py`.

## Compilation

NovaProfil 1.2.0 doit être dans le dépôt Maven local (`mvn install` dans son dossier), puis :

```
mvn package
```

Le jar est `plugin/target/NovaFairySouls-1.0.0.jar`.

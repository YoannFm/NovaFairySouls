# Configuration

Fichier `plugins/NovaFairySouls/config.yml`. Le tableau est généré depuis le fichier livré avec le plugin.

## Toutes les clés

{{CONFIG}}

## Quand un changement est pris en compte

- **Dans les menus** : tout de suite.
- **Dans un fichier modifié à la main** : après `/fs reload`.
- **`storage`, `progress` et `integrations`** : après un redémarrage.

Si un fichier est invalide au moment de `/fs reload`, le plugin garde les anciens réglages et affiche l'erreur.

## Ordre de priorité

Pour un défi, le premier réglage trouvé l'emporte :

1. le défi, dans `souls/<id>.yml` ;
2. le niveau de difficulté, dans `difficulties.yml` ;
3. la section `challenges` de `config.yml`.

Pour les limites, c'est la Fairy Soul, puis son niveau, puis `config.yml`.

## Choix du stockage

| Type | Quand le choisir |
|:-----------------|:------------------------------------------|
| `SQLITE` | Par défaut. Un seul fichier, rien à installer |
| `YAML` | Petit serveur seul. Tout reste en mémoire pour les classements |
| `MARIADB` | Tu as déjà un serveur MariaDB |
| `MYSQL` | Tu as déjà un serveur MySQL. Non testé avec un vrai serveur MySQL |

Changer de type ne copie pas les données. Le plugin n'a pas d'outil de migration.

Avec une base partagée, ne laisse pas un joueur être connecté à deux serveurs en même temps : chaque serveur garde sa copie en mémoire pendant la connexion.

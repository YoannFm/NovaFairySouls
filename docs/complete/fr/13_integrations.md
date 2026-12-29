# Intégrations

Chaque intégration est facultative et se désactive dans `integrations` de `config.yml`. Si l'une échoue au démarrage, le reste du plugin continue.

## NovaProfil

Avec `progress: PROFILE`, chaque profil a sa progression et ses récompenses. Avec `ACCOUNT`, tous les profils d'un joueur partagent la même. Sans NovaProfil, la progression est par joueur.

L'affichage dans le menu `/profile` demande NovaProfil 1.2.0 ou plus. Avec une version plus ancienne, seul cet affichage manque. Les lignes se règlent dans `novaprofil.lore`.

Changer `progress` ne déplace pas les progressions existantes.

## Vault

Vault sert aux récompenses `money` et `permission`. Il faut aussi un plugin d'économie ou de permissions compatible. Sans lui, la récompense n'est pas donnée et l'erreur est écrite dans la console ; les autres récompenses sont données.

## PlaceholderAPI

| Placeholder | Valeur |
|:--------------------------------------|:------------------------|
| `%novafairysouls_collected%` | Récupérées |
| `%novafairysouls_total%` | Total des Fairy Souls actives |
| `%novafairysouls_remaining%` | Restantes |
| `%novafairysouls_percentage%` | Pourcentage |
| `%novafairysouls_completed%` | Fairy Souls réussies |
| `%novafairysouls_attempts%` | Tentatives |
| `%novafairysouls_failed%` | Échecs |
| `%novafairysouls_best%` | Meilleur temps, en secondes |
| `%novafairysouls_has_<id>%` | `yes` ou `no` |
| `%novafairysouls_value_<nom>%` | Valeur brute, par exemple `value_game:maze:wins` |
| `%novafairysouls_category_<valeur>_<catégorie>%` | Dans une catégorie : `collected`, `total`, `remaining` ou `percentage` |

Les valeurs sont celles des joueurs connectés. Pour un joueur hors ligne, elles valent 0. Aucun placeholder ne donne de classement.

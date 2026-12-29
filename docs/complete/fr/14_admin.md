# Guide de l'administrateur

## Sauvegardes

Sauvegarde le dossier `plugins/NovaFairySouls/`, serveur arrêté. Avec MySQL ou MariaDB, sauvegarde aussi les tables dont le nom commence par `nfs_`.

| Table | Contenu |
|:-----------------|:------------------------------------------|
| `nfs_owners` | Nom affiché de chaque propriétaire |
| `nfs_claims` | Fairy Souls récupérées et état de leurs récompenses |
| `nfs_values` | Statistiques et compteurs |
| `nfs_history` | Historique des parties |

## Équilibrer les récompenses

- Laisse `fail-rewards` à 1 pour qu'un joueur ne gagne pas d'objets en échouant exprès.
- Avec `replay-after-success`, les récompenses `when: replay` sont données à chaque réussite. Ajoute un délai avec `cooldown-seconds`.
- Une IA avec `mistakes: 0` ne perd jamais au morpion. Garde `draw: win` pour que le défi reste possible.

## Protection des têtes

Une tête de Fairy Soul résiste aux joueurs, aux explosions, aux pistons et à l'eau. Pour la retirer, utilise `/fs delete`. Les clics fonctionnent même dans une zone de spawn protégée.

## Après un plantage

Les administrateurs en ligne et la console reçoivent un message au chargement du joueur concerné. Demande au joueur ce qu'il a reçu, puis tape `/fs redeliver <joueur> <id>` s'il lui manque ses récompenses.

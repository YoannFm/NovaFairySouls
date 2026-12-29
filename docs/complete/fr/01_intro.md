# Documentation

NovaFairySouls ajoute des têtes à trouver sur ton serveur. Chaque tête, appelée Fairy Soul, lance un ou plusieurs défis. Le joueur qui réussit la récupère et reçoit ses récompenses une seule fois.

## Fonctionnalités clés

- **17 modes de jeu** : duels contre une IA, mémoire, réflexes, réflexion, questions, énigmes et recherche de blocs.
- **5 niveaux de difficulté** déjà réglés, et autant de niveaux personnels que tu veux.
- **Configuration en jeu** avec `/fs admin` : chaque clic est enregistré aussitôt.
- **Récompenses sans doublon** : commandes, objets, argent, expérience, permissions, messages, statistiques et événements.
- **Conditions d'accès** : autre Fairy Soul, niveau, monde, permission, statistique Minecraft, et combinaisons.
- **Statistiques, historique et classements** par joueur, ou par profil avec NovaProfil.
- **Textures de tête au choix**, avec une tête incassable une fois posée.

## Compatibilité

| Élément | Prise en charge |
|:-----------------|:------------------------------------------|
| Serveur | Spigot, Paper et Folia, Minecraft 1.21 et plus |
| Java | 21 ou plus |
| Stockage | YAML, SQLite, MySQL, MariaDB |
| Facultatif | NovaProfil, PlaceholderAPI, Vault |
| Non pris en charge | Minecraft 1.7 à 1.20 |

Le détail de ce qui a été testé, et de ce qui ne l'a pas été, est dans le chapitre « Procédures de test ».

## Vocabulaire

| Mot | Sens |
|:-----------------|:------------------------------------------|
| Fairy Soul | Une tête posée dans le monde, avec ses défis et ses récompenses |
| Défi | Une partie d'un mode de jeu ; une Fairy Soul peut en enchaîner plusieurs |
| Niveau | Un préréglage de `difficulties.yml` : `very-easy`, `easy`, `normal`, `hard`, `expert` |
| Catégorie | Un groupe de Fairy Souls, avec son icône et ses conditions |
| Propriétaire | Le compte du joueur, ou son profil NovaProfil |

## Aide

Avant de demander de l'aide, prépare la version du plugin, celle du serveur, le message de la console et le fichier `souls/<id>.yml` concerné. Retire le mot de passe de la base de données si tu partages `config.yml`.

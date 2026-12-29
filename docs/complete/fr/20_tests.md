# Procédures de test

## Ce qui a été vérifié

Un joueur simulé a joué sur de vrais serveurs, sans échec sur la dernière exécution.

| Serveur | Stockage | Contrôles réussis |
|:----------------------------------|:---------------|:---------------|
| Paper 1.21.11 avec NovaProfil 1.2.0 | MariaDB | 50 sur 50 |
| Folia 1.21.11 avec NovaProfil 1.2.0 | SQLite | 50 sur 50 |
| Spigot 1.21.1 | YAML | 47 sur 47 |
| Paper 1.21.11 avec Vault, EssentialsX, LuckPerms, PlaceholderAPI | SQLite | 55 sur 55 |
| 26.4.1, démarrage seul, sans joueur | SQLite | 3 sur 3 |

Les 17 modes de jeu ont été lancés en jeu sans erreur. Ils n'ont pas tous été joués jusqu'à la victoire par le joueur simulé ; leurs règles sont aussi couvertes par des tests automatiques.

## Ce qui n'a pas été vérifié

- Un vrai serveur MySQL.
- Un joueur connecté sur une version 26.x.
- Un vrai plantage du serveur pendant une remise de récompenses : ce cas est couvert par un test automatique seulement.
- Un grand nombre de joueurs en même temps.

## Contrôle après installation

| Étape | Résultat attendu |
|:------------------------------|:---------------------------------|
| Démarrer le serveur | La console indique `17 types de défis` |
| `/fs create essai` | La tête est posée et l'éditeur s'ouvre |
| « Essayer le défi » | Le jeu s'ouvre, puis « Rien n'a été enregistré » |
| `/fs edit essai challenges.0.type abc` | « Mode de jeu inconnu », le fichier ne change pas |
| Réussir le défi sans être en essai | Les récompenses arrivent une fois |
| Recliquer sur la tête | « Tu as déjà récupéré » |
| Se déconnecter puis revenir | `/fs stats` affiche la même progression |
| `/fs delete essai confirm` | La tête disparaît |

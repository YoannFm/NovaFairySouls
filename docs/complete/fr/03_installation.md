# Installation

## Prérequis

- Un serveur Spigot, Paper ou Folia en 1.21 ou plus, avec Java 21.
- Un accès Internet au premier démarrage : le serveur télécharge le pilote MariaDB, même avec un autre stockage.
- Facultatif : NovaProfil, PlaceholderAPI, Vault avec un plugin d'économie ou de permissions.

## Première installation

1. Arrête le serveur.
2. Copie `NovaFairySouls-{{VERSION}}.jar` dans `plugins/`.
3. Démarre le serveur. Les fichiers sont créés dans `plugins/NovaFairySouls/`.
4. Cherche dans la console la ligne qui indique le nombre de Fairy Souls et `17 types de défis`.

## Créer sa première Fairy Soul

1. Place-toi dans un bloc vide, ou regarde une tête déjà posée.
2. Tape `/fs create fontaine`. La tête est posée et l'éditeur s'ouvre.
3. Ouvre « Défis » et choisis un mode de jeu. Un défi « Mémoire » est déjà présent : supprime-le avec Maj + clic droit s'il ne te convient pas.
4. Ouvre « Récompenses » et ajoute ce que tu veux donner.
5. Clique sur « Essayer le défi ». Rien n'est enregistré ni donné.

## Texture de la tête

La texture accepte trois formes :

- la « Value » d'une tête de minecraft-heads.com ;
- un lien `textures.minecraft.net` ;
- le code qui termine ce lien.

Tu peux aussi tenir une tête en main : sa texture est copiée à la création, ou d'un clic gauche sur « Texture de la tête ».

## Fichiers

| Fichier | Contenu |
|:----------------------|:-------------------------------------|
| `config.yml` | Stockage, limites par défaut, effets, objets des grilles |
| `difficulties.yml` | Réglages de chaque jeu, par niveau |
| `questions.yml` | Questions et énigmes, par thème |
| `categories.yml` | Catégories et leurs conditions |
| `messages.yml` | Textes, titres, sons et particules |
| `souls/<id>.yml` | Une Fairy Soul par fichier |
| `data.db` | Progression des joueurs avec SQLite |
| `data/` | Progression des joueurs avec YAML |

## Mise à jour

1. Arrête le serveur et copie le dossier `plugins/NovaFairySouls/` en lieu sûr.
2. Remplace le jar, puis redémarre.

Une clé absente de `config.yml`, `messages.yml` ou `difficulties.yml` prend la valeur fournie dans le jar : tes fichiers n'ont pas besoin d'être recréés.

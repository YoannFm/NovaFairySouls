# Référence des commandes

Commande principale `/fairysouls`, avec les raccourcis `/fs` et `/fairysoul`. Dans les exemples, `<...>` est obligatoire et `[...]` est facultatif.

## Commandes des joueurs

| Commande | Effet |
|:------------------------------|:---------------------------------|
| `/fs` ou `/fs menu` | Ouvre la collection, par catégorie |
| `/fs stats` | Affiche ses statistiques |
| `/fs top [valeur]` | Affiche un classement |
| `/fs history` | Affiche ses derniers défis |
| `/fs abandon` | Abandonne le défi en cours |

## Commandes des administrateurs

| Commande | Effet |
|:------------------------------|:---------------------------------|
| `/fs admin` | Ouvre toute la configuration en jeu |
| `/fs create <id> [texture]` | Crée une Fairy Soul sur la tête regardée, ou à ta place |
| `/fs edit <id>` | Ouvre l'éditeur de cette Fairy Soul |
| `/fs edit <id> <chemin> <valeur>` | Change un seul réglage |
| `/fs place <id>` | Déplace la Fairy Soul à ta place, ou sur la tête regardée |
| `/fs texture <id> <texture>` | Change la texture |
| `/fs list` | Liste toutes les Fairy Souls |
| `/fs delete <id> confirm` | Supprime la tête et ses réglages ; la progression est conservée |
| `/fs give <joueur> <id> [rewards]` | Attribue une Fairy Soul, avec ses récompenses si tu ajoutes `rewards` |
| `/fs redeliver <joueur> <id>` | Redonne les récompenses bloquées par un plantage |
| `/fs reset <joueur> <id>` | Efface la progression sur une Fairy Soul |
| `/fs reset <joueur> all` | Efface toute la progression du joueur |
| `/fs stat <joueur> <nom> <valeur>` | Ajoute à une statistique personnalisée |
| `/fs stats <joueur>` | Affiche les statistiques d'un joueur |
| `/fs reload` | Recharge les fichiers |

Après `reset`, le joueur peut récupérer de nouveau la Fairy Soul et ses récompenses. Cette commande ne reprend pas les objets déjà donnés.

## Changer un réglage par commande

```
/fs edit fontaine difficulty hard
/fs edit fontaine limits.time-seconds 90
/fs edit fontaine challenges.0.type maze
```

Les listes commencent à 0 : `challenges.0` est le premier défi. La touche Tab propose les chemins courants et les vrais modes de jeu.

## Valeurs de classement

| Valeur | Classement |
|:-----------------|:------------------------------------------|
| `collected` | Fairy Souls récupérées (défaut) |
| `wins` | Fairy Souls réussies, rejouées comprises |
| `best` | Meilleur temps |
| `game:<type>:wins` | Victoires dans un mode de jeu |
| `game:<type>:best` | Meilleur temps dans un mode de jeu |
| `stat:<nom>` | Statistique personnalisée |

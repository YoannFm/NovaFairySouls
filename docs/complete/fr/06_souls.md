# Fairy Souls : fichier et réglages

## Exemple commenté

Ce modèle est livré dans `souls/exemple.yml`. Il est désactivé.

{{EXEMPLE}}

## Réglages principaux

| Clé | Rôle |
|:-----------------|:------------------------------------------|
| `name` | Nom affiché, avec couleurs `&a` ou `&#RRGGBB` |
| `enabled` | `false` : la tête n'est plus jouable et ne compte plus dans le total |
| `category` | Clé d'une catégorie de `categories.yml` |
| `difficulty` | Niveau utilisé par les défis qui n'en précisent pas |
| `location` | `monde,x,y,z` |
| `texture` | Texture de la tête |
| `challenges` | Défis joués à la suite |
| `limits` | Remplace seulement les limites citées |
| `conditions` | Toutes doivent être remplies |
| `rewards` | Récompenses |

L'identifiant est le nom du fichier : minuscules, chiffres, `-` et `_`.

## Conditions

{{CONDITIONS}}

Chaque condition accepte `message`, le texte affiché quand elle bloque. Pour `category` sans `value`, il faut toutes les Fairy Souls de la catégorie. Les conditions `all`, `any` et `not` contiennent leur propre liste `conditions`.

## Récompenses

{{RECOMPENSES}}

Tu peux filtrer chaque récompense :

| Filtre | Effet |
|:-----------------|:------------------------------------------|
| `when` | `success` (défaut, une seule fois), `fail` ou `replay` |
| `max-attempts` | Seulement si réussi en ce nombre de tentatives ou moins |
| `max-seconds` | Seulement si fini dans ce temps |
| `min-score` | Seulement à partir de ce score |
| `difficulties` | Seulement pour ces niveaux de Fairy Soul |

`replay` demande `replay-after-success: true`. Si l'inventaire est plein, les objets tombent aux pieds du joueur.

Variables utilisables dans les commandes, messages, noms et descriptions : `{player}`, `{uuid}`, `{soul}`, `{id}`, `{attempts}`, `{time}`, `{score}`, `{difficulty}`.

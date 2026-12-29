# Messages

## Format

Un message est un texte, ou une section avec `chat`, `title`, `subtitle`, `actionbar`, `sound` et `particle` :

```
success:
  title: '&aRéussi !'
  subtitle: '&7en {time} s'
  sound: 'entity.player.levelup;1;1'
  particle: 'HAPPY_VILLAGER;30'
```

- Le son s'écrit `son;volume;hauteur` et la particule `NOM;quantité`.
- Mets `''` pour couper une ligne.
- Une clé supprimée reprend sa valeur d'origine.

## Catalogue

Messages livrés, sans leurs codes couleur. Les textes des menus d'administration sont dans les sections `admin`, `fields` et `editor` du même fichier.

{{MESSAGES}}

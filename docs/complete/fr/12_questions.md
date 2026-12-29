# Questions, énigmes et catégories

## Banque de questions

Le fichier `questions.yml` contient une liste par thème :

{{THEMES}}

Tu peux ajouter un thème, dans le fichier ou en jeu. Pour l'utiliser, cite-le dans `themes` du défi, ou dans `challenges.quiz.default-themes` de `config.yml`.

## Format d'une question

```
mon_theme:
  - level: easy
    text: "De quelle couleur est l'émeraude ?"
    answers: [vert, verte]
    hints: ["Comme l'herbe."]
  - level: normal
    text: "Quel bloc explose ?"
    answers: [TNT]
    choices: [TNT, Pierre, Sable]
```

- `answers` : les majuscules, les accents et les espaces en trop sont ignorés.
- `choices` : transforme la question en menu. L'une des réponses doit y figurer.
- `hints` : un indice est donné après chaque erreur, ou quand le joueur écrit `indice`.

## Questions propres à un défi

Un défi `quiz`, `riddle`, `math` ou `sequence` peut avoir sa propre liste `questions`. Elles sont alors toutes posées, dans l'ordre, et il faut toutes les réussir. Change ce comportement avec `count`, `required` et `random`.

## Catégories

```
default:
  name: '&dFairy Souls'
  material: AMETHYST_SHARD
  conditions: []
```

Les conditions d'une catégorie s'appliquent à toutes ses Fairy Souls, avant les leurs.

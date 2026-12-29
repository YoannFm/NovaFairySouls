# Cas d'usage pas à pas

## Une énigme au spawn

1. Tape `/fs create fontaine` à l'endroit voulu.
2. Dans « Défis », supprime « Mémoire » et ajoute « Énigme ».
3. Ouvre l'énigme, puis « Questions et énigmes », et écris ta question et sa réponse.
4. Dans « Récompenses », ajoute « Expérience » et règle la valeur.

```
challenges:
  - type: riddle
    tries: 3
    questions:
      - text: "Je tombe sans me faire mal. Qui suis-je ?"
        answers: [pluie, la pluie]
        hints: ["Regarde le ciel."]
rewards:
  - {type: xp, value: 100}
```

## Un parcours dans l'ordre

La deuxième tête ne s'ouvre qu'après la première :

```
conditions:
  - {type: soul, name: fontaine, message: "&cTrouve d'abord la fontaine."}
```

## Une chasse aux blocs

1. Ajoute « Chasse aux blocs » dans « Défis ».
2. Clique sur les blocs dans l'ordre voulu, puis écris `fini`.
3. Règle « Dans l'ordre » sur non si l'ordre ne compte pas. Quand l'ordre compte, un mauvais bloc de la liste fait perdre.

Donne assez de temps au joueur : la limite du niveau `normal` est de 120 secondes.

## Un défi expert avec bonus de rapidité

```
difficulty: expert
challenges:
  - {type: sudoku}
rewards:
  - {type: item, value: diamond, amount: 10}
  - {type: item, value: netherite_ingot, max-seconds: 600}
```

## Une seule chance

```
limits:
  max-attempts: 1
  on-disconnect: IGNORE
```

`IGNORE` évite de punir un joueur qui perd sa connexion. En contrepartie, un tricheur peut se déconnecter pour ne pas compter son essai.

## Un événement limité

1. Crée une catégorie `noel` avec `/fs admin`.
2. Range les têtes de l'événement dans cette catégorie.
3. Quand l'événement est fini, désactive-les avec `/fs edit <id> enabled false`. La progression est conservée.

## Récompenser toute la collection

Crée une dernière Fairy Soul sans défi, avec une condition de nombre. Un simple clic la valide :

```
challenges: []
conditions:
  - {type: count, value: 20}
rewards:
  - {type: command, value: "lp user {player} permission set titre.fee true"}
```

La commande de cet exemple demande LuckPerms.

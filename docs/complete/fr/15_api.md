# API développeur

C'est la première version publiée de l'API. Elle se trouve dans le module `api`, sans dépendance à Bukkit.

## Accéder à l'API

Ajoute `NovaFairySouls` à `softdepend` dans ton `plugin.yml`, puis :

```
FairySoulsAPI api = Bukkit.getServicesManager()
        .load(FairySoulsAPI.class);
```

## Méthodes

{{API}}

`getStats` renvoie `null` tant que les données du joueur chargent. Le rappel de `getTop` arrive hors du thread principal.

## Événement

`FairySoulEvent` est appelé sur le thread du joueur. `getSoul()` donne l'identifiant et `getValue()` une précision.

| Type | Moment |
|:-----------------|:------------------------------------------|
| `START` | Le défi commence |
| `SUCCESS` | Tous les défis sont réussis |
| `FAIL` | Échec : `getValue()` vaut `FAIL`, `TIMEOUT` ou `ABANDON` |
| `COLLECT` | Première récupération, ou attribution par un administrateur |
| `CUSTOM` | Récompense `event` : `getValue()` donne le texte configuré |

```
@EventHandler
public void onSoul(FairySoulEvent event) {
    if (event.getType() == FairySoulEvent.Type.COLLECT)
        getLogger().info(event.getPlayer().getName()
                + " a trouvé " + event.getSoul());
}
```

## Ajouter un mode de jeu

Un défi étend `Challenge` et ne dépend pas de Minecraft. Enregistre-le au démarrage de ton plugin :

```
public final class PileOuFace extends Challenge {
    private final boolean heads;

    public PileOuFace(Params params, Random random) {
        heads = random.nextBoolean();
    }

    @Override
    public void start(long now) {
        say("Pile ou face ?");
    }

    @Override
    public boolean chat() {
        return true;
    }

    @Override
    public void answer(String text) {
        if (text.equalsIgnoreCase(heads ? "face" : "pile"))
            win();
        else
            lose();
    }
}
```

```
api.registerChallenge("pile_ou_face", PileOuFace::new);
```

Le type devient utilisable dans les menus et les fichiers. Pour un jeu avec une grille, redéfinis `size()`, `cell(int)` et `click(int, long)`.

## Modules

| Module | Métier | Minecraft |
|:-----------------|:------------------------------|:------------|
| `api` | API publique et contrat d'un défi | Non |
| `challenges` | Jeux, IA, calculs, questions | Non |
| `storage` | YAML, SQLite, MySQL, MariaDB | Non |
| `core` | Parties, limites, récompenses, statistiques | Non |
| `bukkit` | Têtes, menus, commandes, Folia | Oui |
| `integrations` | NovaProfil, PlaceholderAPI, Vault | Oui |
| `plugin` | Jar final et fichiers livrés | Oui |

## Compiler

Installe d'abord NovaProfil 1.2.0 dans le dépôt Maven local, avec `mvn install` dans son dossier. Ensuite :

```
mvn package
```

Le jar est créé dans `plugin/target/`.

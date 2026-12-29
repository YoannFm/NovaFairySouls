# Déroulement d'un défi

## Du clic à la récompense

1. Le joueur clique sur la tête. S'il a déjà un défi en cours sur cette tête, son menu se rouvre.
2. Le plugin vérifie dans cet ordre : Fairy Soul active, pas déjà récupérée, conditions, nombre de tentatives, droit de réessayer, délai d'attente.
3. Il vérifie que tous les défis sont bien réglés. Sinon le joueur voit un message et les administrateurs reçoivent le détail. Aucune tentative n'est comptée.
4. Les défis se jouent à la suite. Un échec arrête tout.
5. À la fin, la Fairy Soul est enregistrée comme récupérée, puis les récompenses sont données.

Un joueur ne joue qu'un défi à la fois. Les parties des autres joueurs sont indépendantes, même sur la même tête.

## Répondre et abandonner

Quand un défi attend une réponse écrite, le message du joueur est caché aux autres. Pour abandonner, il écrit `abandonner` ou tape `/fs abandon`.

Fermer le menu n'abandonne pas : le temps continue, et la tête rouvre le défi. Le réglage `close-abandons` change ce comportement.

## Issue d'une partie

| Issue | Tentative comptée | Récompenses d'échec |
|:-----------------|:---------------------|:---------------------|
| Défi raté | Oui | Oui |
| Temps écoulé | Selon `on-timeout` | Avec `FAIL` seulement |
| Abandon | Selon `on-abandon` | Avec `FAIL` seulement |
| Déconnexion ou changement de profil | Selon `on-disconnect` | Jamais |

`FAIL` compte et récompense l'échec, `COUNT` compte seulement, `IGNORE` ne laisse aucune trace.

Les récompenses d'échec sont limitées par `fail-rewards` : une fois par joueur et par Fairy Soul par défaut.

## Temps imparti

Si la Fairy Soul fixe `limits.time-seconds`, ce temps couvre tous ses défis. Sinon, le plugin additionne le temps prévu pour chacun. La valeur `0` retire la limite.

## Score

Le score va de 0 à 100. Il vaut 100 pour une victoire, sauf pour les questions (part de bonnes réponses) et pour les cibles (part de cibles touchées). Avec plusieurs défis, c'est la moyenne.

## Protection des récompenses

Une Fairy Soul ne peut être récupérée qu'une fois par propriétaire : c'est le stockage qui le garantit, pas la mémoire du serveur.

- Si le joueur part avant la remise, ses récompenses l'attendent à son retour.
- Si le serveur plante pendant la remise, le plugin ne peut pas savoir ce que le joueur a gardé. Avec `HOLD`, les administrateurs sont prévenus et décident avec `/fs redeliver`. Avec `GIVE`, tout est redonné, au risque d'un doublon.

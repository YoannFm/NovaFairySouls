# Configuration en jeu

Tape `/fs admin`. Tout ce qui suit demande la permission `novafairysouls.admin`.

## Écran principal

| Bouton | Contenu |
|:----------------------|:-------------------------------------|
| Fairy Souls | Toutes les têtes, à modifier une par une |
| Créer une Fairy Soul ici | Demande un identifiant puis ouvre l'éditeur |
| Réglages généraux | Progression, effets, mots du chat, lignes dans NovaProfil |
| Limites | Limites par défaut |
| Niveaux de difficulté | Réglages de chaque jeu, par niveau |
| Catégories | Nom, icône et conditions |
| Questions et énigmes | Banques de questions, par thème |
| Récompenses communes | Ajoutées à celles de chaque Fairy Soul |
| Textes, sons et particules | Contenu de `messages.yml` |
| Objets des grilles | Matériaux affichés dans les jeux |
| Recharger les fichiers | Comme `/fs reload` |

## Clics

| Action | Effet |
|:----------------------|:-------------------------------------|
| Clic gauche ou droit sur un nombre | Augmente ou diminue |
| Maj + clic sur un nombre | Pas dix fois plus grand |
| Touche « jeter » sur un nombre | Écrire la valeur dans le chat |
| Touche « échanger les mains » | Revenir à la valeur par défaut |
| Maj + clic droit sur un élément | Supprimer |
| Maj + clic gauche sur un élément de liste | Avancer d'une place |

Quand le plugin attend un texte, écris `annuler` pour revenir en arrière.

## Récompense « objet »

Prends l'objet en main et clique sur « Valeur » : ses enchantements et ses autres données sont copiés, avec la quantité.

## Chasse aux blocs

Quand tu ajoutes ce défi, le plugin te demande de cliquer sur les blocs du monde. Écris ensuite `fini`. Sans bloc choisi, le défi n'est pas ajouté.

## Essayer et dupliquer

« Essayer le défi » ignore les conditions et les limites de tentatives. Rien n'est enregistré ni donné. « Dupliquer » copie tous les réglages sauf le lieu : place ensuite la copie avec « Déplacer ici ».

## Éditeur avancé

Il parcourt le fichier clé par clé et permet de modifier un réglage absent des autres écrans.

Modifier une Fairy Soul en jeu réécrit son fichier sans tes commentaires. Les autres fichiers gardent les leurs.

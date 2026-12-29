# Dépannage et questions fréquentes

**« Cette Fairy Soul n'est pas encore prête »**

Un défi est incomplet, par exemple une chasse aux blocs sans bloc. Les administrateurs en ligne et la console reçoivent la cause exacte. Ouvre `/fs edit <id>` et complète le défi.

**« Mode de jeu inconnu »**

Le nom du type est mal écrit ou contient une majuscule. Choisis-le dans la liste du menu.

**La tête n'apparaît pas**

Vérifie que la Fairy Soul est active et que son monde est chargé. La console indique « lieu introuvable » si le monde n'existe pas.

**La tête garde l'apparence de Steve ou d'Alex**

La texture est vide ou illisible. Utilise la « Value » de minecraft-heads.com, pas le nom du joueur.

**Le plugin se désactive au démarrage**

Le stockage est injoignable ou un fichier est invalide. La console affiche « Démarrage impossible » avec la cause.

**Un joueur n'a pas reçu son argent**

Il faut Vault et un plugin d'économie. L'erreur est dans la console. Une récompense refusée n'est pas redonnée automatiquement : donne-la toi-même.

**Les Fairy Souls n'apparaissent pas dans /profile**

Il faut NovaProfil 1.2.0 ou plus et `integrations.NovaProfil: true`.

**Un joueur a tout perdu après un changement de profil**

Avec `progress: PROFILE`, chaque profil a sa propre progression. Il la retrouve en revenant sur son ancien profil.

**Je veux refaire tester une Fairy Soul à un joueur**

Tape `/fs reset <joueur> <id>`. Pour tes propres essais, utilise plutôt « Essayer le défi ».

**Comment traduire le plugin ?**

Modifie `messages.yml`. Le plugin est livré en français uniquement.

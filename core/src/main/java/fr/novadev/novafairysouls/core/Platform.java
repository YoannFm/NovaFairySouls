package fr.novadev.novafairysouls.core;

import fr.novadev.novafairysouls.api.Challenge;
import fr.novadev.novafairysouls.api.Params;

import java.util.UUID;

/** Tout ce que le cœur demande au serveur de jeu. Une autre version de Minecraft = une autre implémentation. */
public interface Platform {

    /** Propriétaire de la progression (compte ou profil actif), ou null si le joueur n'est pas prêt. */
    String owner(UUID player);

    /** Exécute sur le thread du joueur, ou {@code offline} s'il est parti. L'une des deux tâches est appelée, sauf arrêt du serveur. */
    void run(UUID player, Runnable task, Runnable offline);

    /** Condition propre au jeu : permission, niveau, monde... */
    boolean condition(UUID player, Params condition);

    /** Affiche ou met à jour la grille du défi en cours. */
    void render(Session session);

    /** Appelé dix fois par seconde. {@code left} : millisecondes restantes, ou -1 sans limite. */
    void time(Session session, long left);

    /** Ferme les affichages d'une partie terminée. */
    void close(Session session);

    /** Message, titre, son... configurés dans messages.yml. */
    void feedback(UUID player, Challenge.Text text);

    /** Donne une récompense. {@code args} : valeurs à remplacer dans les textes. */
    void reward(UUID player, Params reward, Object[] args) throws Exception;

    /** Signale une étape aux autres plugins : START, SUCCESS, FAIL, COLLECT ou CUSTOM. */
    void event(UUID player, String type, String soul, String value);

    /** Écrit le joueur sur le disque : ses récompenses survivent alors à un plantage. */
    void save(UUID player);

    /** Prévient la console et les administrateurs connectés. */
    void alert(String message);

    void error(String message, Throwable error);
}

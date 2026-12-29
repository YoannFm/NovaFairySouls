package fr.novadev.novafairysouls.core;

import fr.novadev.novafairysouls.api.Challenge;
import fr.novadev.novafairysouls.api.Params;

import java.util.List;
import java.util.UUID;

/** Partie d'un joueur, indépendante de celles des autres. Utilisée seulement sur le thread de ce joueur. */
public final class Session {

    public final UUID player;
    public final String owner;
    public final Soul soul;
    public final long start;
    /** Temps accordé en millisecondes, 0 = illimité. */
    public final long limit;
    /** Essai d'un administrateur : rien n'est enregistré ni donné. */
    final boolean trial;
    final Params limits;
    final List<Params> stages;
    int stage = -1;
    int scores;
    long stageStart;
    /** volatile : lu aussi par le thread du chat. */
    volatile Challenge challenge;

    Session(UUID player, String owner, Soul soul, Params limits, long limit, List<Params> stages, long start, boolean trial) {
        this.player = player;
        this.owner = owner;
        this.soul = soul;
        this.limits = limits;
        this.stages = stages;
        this.start = start;
        this.trial = trial;
        this.limit = limit;
    }

    public Challenge challenge() {
        return challenge;
    }

    public String type() {
        return stages.get(stage).text("type", "?");
    }

    /** Vrai si fermer le menu abandonne la partie, sinon elle continue et la tête la rouvre. */
    public boolean closeAbandons() {
        return limits.flag("close-abandons", false);
    }
}

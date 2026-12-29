package fr.novadev.novafairysouls.bukkit;

import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/** Étape d'un défi. Appelé sur le thread du joueur. */
public final class FairySoulEvent extends PlayerEvent {

    public enum Type {
        START, SUCCESS,
        /** Échec : {@link #getValue()} vaut FAIL, TIMEOUT ou ABANDON. */
        FAIL,
        /** Première récupération, ou attribution par un administrateur. */
        COLLECT,
        /** Récompense « event » : {@link #getValue()} est le texte configuré. */
        CUSTOM
    }

    private static final HandlerList HANDLERS = new HandlerList();

    private final Type type;
    private final String soul;
    private final String value;

    FairySoulEvent(Player player, Type type, String soul, String value) {
        super(player);
        this.type = type;
        this.soul = soul;
        this.value = value;
    }

    public Type getType() {
        return type;
    }

    public String getSoul() {
        return soul;
    }

    public String getValue() {
        return value;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

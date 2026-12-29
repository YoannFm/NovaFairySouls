package fr.novadev.novafairysouls.api;

import java.util.ArrayList;
import java.util.List;

/**
 * Une partie en cours, pour un seul joueur. Ne connaît pas Minecraft : elle décrit ce qu'il faut afficher
 * et reçoit les actions du joueur. Toujours appelée sur un seul thread à la fois.
 */
public abstract class Challenge {

    public enum State { RUNNING, WON, LOST }

    /** Crée une partie avec les réglages de la Fairy Soul, complétés par ceux de la difficulté. */
    public interface Factory {
        Challenge create(Params params, java.util.Random random);
    }

    private final List<Text> notices = new ArrayList<>();
    private State state = State.RUNNING;
    private boolean changed = true;

    public final State state() {
        return state;
    }

    protected final void win() {
        state = State.WON;
        changed = true;
    }

    protected final void lose() {
        state = State.LOST;
        changed = true;
    }

    /** Demande un nouvel affichage de la grille. */
    protected final void redraw() {
        changed = true;
    }

    /** Envoie un message au joueur. */
    protected final void say(String key, Object... args) {
        notices.add(new Text(key, args));
    }

    public final boolean takeChanged() {
        boolean was = changed;
        changed = false;
        return was;
    }

    public final List<Text> takeNotices() {
        List<Text> out = new ArrayList<>(notices);
        notices.clear();
        return out;
    }

    /** Nombre de cases de la grille (multiple de 9, 54 au plus), ou 0 pour un défi sans menu. */
    public int size() {
        return 0;
    }

    /** Vrai si le défi attend une réponse écrite dans le chat. */
    public boolean chat() {
        return false;
    }

    /** Case à afficher, ou null si elle est vide. */
    public Cell cell(int slot) {
        return null;
    }

    public void start(long now) {
    }

    /** Appelé environ dix fois par seconde. */
    public void tick(long now) {
    }

    public void click(int slot, long now) {
    }

    public void answer(String text) {
    }

    /** Clic sur un bloc du monde, "monde,x,y,z". Renvoie vrai si le défi l'utilise. */
    public boolean block(String position) {
        return false;
    }

    /** Résultat de 0 à 100, utilisable dans les conditions des récompenses. */
    public int score() {
        return state == State.WON ? 100 : 0;
    }

    /** Message à traduire : clé de messages.yml et valeurs ("nom", valeur, ...). Une clé inconnue est affichée telle quelle. */
    public static final class Text {
        public final String key;
        public final Object[] args;

        public Text(String key, Object... args) {
            this.key = key;
            this.args = args;
        }
    }

    /** Case d'une grille. Le symbole ("red", "memory:3") est associé à un matériau dans config.yml. */
    public static final class Cell {
        public final String symbol;
        public final int amount;
        public final String label;

        public Cell(String symbol) {
            this(symbol, 1, null);
        }

        /** @param label texte affiché, ou null pour celui de messages.yml */
        public Cell(String symbol, int amount, String label) {
            this.symbol = symbol;
            this.amount = amount;
            this.label = label;
        }
    }
}

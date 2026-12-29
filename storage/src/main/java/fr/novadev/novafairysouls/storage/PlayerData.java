package fr.novadev.novafairysouls.storage;

import fr.novadev.novafairysouls.api.FairySoulsAPI.HistoryEntry;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Progression d'un propriétaire (compte ou profil). Lisible depuis n'importe quel thread. */
public final class PlayerData {

    public static final int HISTORY = 50;

    /** Soul récupérée, avec de quoi recalculer ses récompenses si elles n'ont pas encore été données. */
    public static final class Claim {
        /** Récompenses à donner. */
        public static final int PENDING = 0;
        /** Récompenses données et joueur sauvegardé, ou soul attribuée sans récompense. */
        public static final int DONE = 1;
        /** Remise commencée. Retrouvé tel quel au chargement : le serveur a planté pendant la remise. */
        public static final int GIVING = 2;

        public final long at;
        public final long attempts;
        public final long millis;
        public final int score;
        /** {@link #PENDING}, {@link #DONE} ou {@link #GIVING}. */
        public final int state;

        public Claim(long at, long attempts, long millis, int score, int state) {
            this.at = at;
            this.attempts = attempts;
            this.millis = millis;
            this.score = score;
            this.state = state;
        }

        public Claim state(int value) {
            return new Claim(at, attempts, millis, score, value);
        }
    }

    /** Modification d'une valeur : ajoute, remplace, ou garde le minimum. */
    public static final class Change {
        public enum Kind { ADD, SET, MIN }

        public final Kind kind;
        public final String name;
        public final long value;

        public Change(Kind kind, String name, long value) {
            this.kind = kind;
            this.name = name;
            this.value = value;
        }

        public long apply(Long old) {
            if (old == null || kind == Kind.SET)
                return value;
            return kind == Kind.ADD ? old + value : Math.min(old, value);
        }
    }

    public final Map<String, Long> values = new ConcurrentHashMap<>();
    public final Map<String, Claim> claims = new ConcurrentHashMap<>();
    /** Du plus récent au plus ancien, {@link #HISTORY} lignes au plus. */
    public final List<HistoryEntry> history = new CopyOnWriteArrayList<>();

    public long value(String name) {
        return values.getOrDefault(name, 0L);
    }

    public void apply(List<Change> changes, HistoryEntry entry) {
        for (Change change : changes)
            values.compute(change.name, (name, old) -> change.apply(old));
        if (entry != null) {
            history.add(0, entry);
            while (history.size() > HISTORY)
                history.remove(history.size() - 1);
        }
    }
}

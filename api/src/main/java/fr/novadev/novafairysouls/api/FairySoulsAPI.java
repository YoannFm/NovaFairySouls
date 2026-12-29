package fr.novadev.novafairysouls.api;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * API de NovaFairySouls : {@code Bukkit.getServicesManager().load(FairySoulsAPI.class)}.
 * Un « propriétaire » est l'UUID du compte Minecraft, ou celui du profil NovaProfil si la progression est par profil.
 */
public interface FairySoulsAPI {

    /** Statistiques d'un joueur connecté, ou null tant que ses données ne sont pas chargées. Lecture en mémoire. */
    Stats getStats(UUID player);

    /** Statistiques d'un propriétaire déjà en mémoire (profils d'un joueur connecté), ou null. */
    Stats getOwnerStats(String owner);

    /** Statistiques dans une seule catégorie, ou null si les données ne sont pas chargées. */
    Stats getCategoryStats(UUID player, String category);

    /** Identifiants des Fairy Souls récupérées par un joueur connecté. */
    Set<String> getCollected(UUID player);

    Set<String> getSouls();

    /** Dernières parties d'un joueur connecté, de la plus récente à la plus ancienne. */
    List<HistoryEntry> getHistory(UUID player);

    /** Classement sur une valeur : "collected", "wins", "best" (temps, croissant), "game:maze:wins", "stat:&lt;nom&gt;"... Rappel hors du thread principal. */
    void getTop(String value, int limit, Consumer<List<Rank>> callback);

    /** Ajoute à une statistique personnalisée, utilisable dans les conditions ("type: stat"). */
    void addStat(UUID player, String name, long amount);

    /** Ajoute un type de défi. À appeler au démarrage ; remplace un type existant de même nom. */
    void registerChallenge(String type, Challenge.Factory factory);

    final class Stats {
        public final int collected;
        public final int total;
        public final long wins;
        public final long attempts;
        public final long losses;
        /** Meilleur temps en millisecondes, 0 si aucun. */
        public final long bestMillis;
        /** Temps cumulé des défis réussis, en millisecondes. */
        public final long totalMillis;

        public Stats(int collected, int total, long wins, long attempts, long losses, long bestMillis, long totalMillis) {
            this.collected = collected;
            this.total = total;
            this.wins = wins;
            this.attempts = attempts;
            this.losses = losses;
            this.bestMillis = bestMillis;
            this.totalMillis = totalMillis;
        }

        public int remaining() {
            return total - collected;
        }

        /** Pourcentage arrondi vers le bas : 100 seulement si tout est récupéré. */
        public int percentage() {
            return total == 0 ? 0 : collected * 100 / total;
        }
    }

    final class HistoryEntry {
        public final String soul;
        /** SUCCESS, FAIL, TIMEOUT, ABANDON ou DISCONNECT. */
        public final String result;
        public final long millis;
        public final int score;
        public final long at;

        public HistoryEntry(String soul, String result, long millis, int score, long at) {
            this.soul = soul;
            this.result = result;
            this.millis = millis;
            this.score = score;
            this.at = at;
        }
    }

    final class Rank {
        public final String name;
        public final long value;

        public Rank(String name, long value) {
            this.name = name;
            this.value = value;
        }
    }
}

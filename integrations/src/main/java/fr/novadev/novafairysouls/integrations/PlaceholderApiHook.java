package fr.novadev.novafairysouls.integrations;

import fr.novadev.novafairysouls.api.FairySoulsAPI.Stats;
import fr.novadev.novafairysouls.bukkit.FairySouls;
import fr.novadev.novafairysouls.bukkit.Integration;
import fr.novadev.novafairysouls.core.Engine;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;

import java.util.UUID;

/** %novafairysouls_...% : voir le README pour la liste. */
public final class PlaceholderApiHook implements Integration {

    @Override
    public String plugin() {
        return "PlaceholderAPI";
    }

    @Override
    public void enable(FairySouls plugin) {
        new Expansion(plugin).register();
    }

    private static final class Expansion extends PlaceholderExpansion {
        private final FairySouls plugin;

        Expansion(FairySouls plugin) {
            this.plugin = plugin;
        }

        @Override
        public String getIdentifier() {
            return "novafairysouls";
        }

        @Override
        public String getAuthor() {
            return "NovaDev";
        }

        @Override
        public String getVersion() {
            return plugin.getDescription().getVersion();
        }

        @Override
        public boolean persist() {
            return true;
        }

        @Override
        public String onRequest(OfflinePlayer player, String key) {
            if (player == null)
                return "";
            Engine engine = plugin.engine();
            UUID id = player.getUniqueId();
            if (key.startsWith("has_"))
                return engine.getCollected(id).contains(key.substring(4)) ? "yes" : "no";
            if (key.startsWith("value_"))
                return String.valueOf(engine.value(id, key.substring(6)));
            Stats stats;
            if (key.startsWith("category_")) {
                // category_<valeur>_<catégorie> : la catégorie est à la fin, elle peut contenir des « _ ».
                String[] parts = key.split("_", 3);
                if (parts.length < 3)
                    return null;
                stats = engine.getCategoryStats(id, parts[2]);
                key = parts[1];
            } else {
                stats = engine.getStats(id);
            }
            if (stats == null)
                stats = new Stats(0, 0, 0, 0, 0, 0, 0);
            switch (key) {
                case "collected":
                    return String.valueOf(stats.collected);
                case "total":
                    return String.valueOf(stats.total);
                case "remaining":
                    return String.valueOf(stats.remaining());
                case "percentage":
                    return String.valueOf(stats.percentage());
                case "completed":
                    return String.valueOf(stats.wins);
                case "attempts":
                    return String.valueOf(stats.attempts);
                case "failed":
                    return String.valueOf(stats.losses);
                case "best":
                    return Engine.seconds(stats.bestMillis);
                default:
                    return null;
            }
        }
    }
}
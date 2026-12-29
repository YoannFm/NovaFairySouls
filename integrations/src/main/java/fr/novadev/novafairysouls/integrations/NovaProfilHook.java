package fr.novadev.novafairysouls.integrations;

import fr.novadev.novafairysouls.api.FairySoulsAPI.Stats;
import fr.novadev.novafairysouls.bukkit.FairySouls;
import fr.novadev.novafairysouls.bukkit.Integration;
import fr.novadev.novafairysouls.core.Engine;
import fr.novadev.novaprofil.api.Profile;
import fr.novadev.novaprofil.api.ProfileAPI;
import fr.novadev.novaprofil.api.ProfileEvent;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Progression séparée par profil, et lignes Fairy Souls dans le menu /profile. */
public final class NovaProfilHook implements Integration {

    @Override
    public String plugin() {
        return "NovaProfil";
    }

    @Override
    public void enable(FairySouls plugin) {
        ProfileAPI api = Bukkit.getServicesManager().load(ProfileAPI.class);
        if (api == null)
            throw new IllegalStateException("API de NovaProfil absente");
        boolean perProfile = !plugin.engine().config().main.text("progress", "PROFILE").equalsIgnoreCase("ACCOUNT");
        if (perProfile) {
            plugin.owners(new ProfileOwners(api));
            Bukkit.getPluginManager().registerEvents(new ProfileListener(plugin), plugin);
        }
        try {
            api.registerLoreProvider(profile -> lore(plugin, (perProfile ? profile.getId() : profile.getAccount()).toString()));
        } catch (NoSuchMethodError old) {
            plugin.getLogger().warning("NovaProfil 1.2.0 ou plus est nécessaire pour afficher les Fairy Souls dans /profile. Le reste fonctionne.");
        }
    }

    private static List<String> lore(FairySouls plugin, String owner) {
        Stats stats = plugin.engine().getOwnerStats(owner);
        List<String> out = new ArrayList<>();
        if (stats == null)
            return out;
        for (String line : plugin.engine().config().main.texts("novaprofil.lore"))
            out.add(line.replace("{collected}", String.valueOf(stats.collected)).replace("{total}", String.valueOf(stats.total))
                    .replace("{remaining}", String.valueOf(stats.remaining())).replace("{percentage}", String.valueOf(stats.percentage()))
                    .replace("{wins}", String.valueOf(stats.wins)).replace("{attempts}", String.valueOf(stats.attempts))
                    .replace("{losses}", String.valueOf(stats.losses)).replace("{best}", Engine.seconds(stats.bestMillis)));
        return out;
    }

    private static final class ProfileOwners implements FairySouls.Owners {
        private final ProfileAPI api;

        ProfileOwners(ProfileAPI api) {
            this.api = api;
        }

        @Override
        public String active(UUID player) {
            Profile profile = api.getActiveProfile(player);
            return profile == null ? null : profile.getId().toString();
        }

        @Override
        public String selected(UUID player) {
            Profile profile = api.getSelectedProfile(player);
            if (profile == null)
                throw new IllegalStateException("ce joueur n'a pas encore de profil");
            return profile.getId().toString();
        }

        @Override
        public Map<String, String> all(UUID player, String playerName) {
            Map<String, String> out = new HashMap<>();
            for (Profile profile : api.getProfiles(player))
                out.put(profile.getId().toString(), playerName + " (" + profile.getName() + ")");
            return out;
        }
    }

    /** Public : Bukkit doit pouvoir appeler les écouteurs. */
    public static final class ProfileListener implements Listener {
        private final FairySouls plugin;

        ProfileListener(FairySouls plugin) {
            this.plugin = plugin;
        }

        @EventHandler
        public void onProfile(ProfileEvent event) {
            Player player = Bukkit.getPlayer(event.getProfile().getAccount());
            if (event.getType() == ProfileEvent.Type.UNLOAD)
                plugin.leave(event.getProfile().getAccount());
            else if (event.getType() == ProfileEvent.Type.LOAD && player != null)
                plugin.join(player);
        }
    }
}
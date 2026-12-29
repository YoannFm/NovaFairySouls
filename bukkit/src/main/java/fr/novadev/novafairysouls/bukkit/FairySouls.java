package fr.novadev.novafairysouls.bukkit;

import fr.novadev.novafairysouls.api.FairySoulsAPI;
import fr.novadev.novafairysouls.api.Params;
import fr.novadev.novafairysouls.core.Config;
import fr.novadev.novafairysouls.core.Engine;
import fr.novadev.novafairysouls.core.Soul;
import fr.novadev.novafairysouls.storage.Storage;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.logging.Level;

/** Plugin Bukkit : relie le cœur, les menus et les intégrations. */
public final class FairySouls extends JavaPlugin {

    /** À qui appartient la progression. Remplacé par l'intégration NovaProfil. */
    public interface Owners {
        /** Propriétaire actif, ou null si le joueur n'est pas encore prêt. */
        String active(UUID player);

        /** Dernier propriétaire utilisé, même hors ligne. */
        String selected(UUID player);

        /** Tous les propriétaires d'un joueur, avec le nom à afficher dans les classements. */
        Map<String, String> all(UUID player, String playerName);
    }

    private Owners owners = new Owners() {
        @Override
        public String active(UUID player) {
            return player.toString();
        }

        @Override
        public String selected(UUID player) {
            return player.toString();
        }

        @Override
        public Map<String, String> all(UUID player, String playerName) {
            return Map.of(player.toString(), playerName);
        }
    };

    private final Map<UUID, Set<String>> loaded = new ConcurrentHashMap<>();
    private final Map<UUID, Consumer<String>> prompts = new ConcurrentHashMap<>();
    private final Map<UUID, java.util.List<String>> recorders = new ConcurrentHashMap<>();
    private volatile Map<String, String> heads = Map.of();
    private BiConsumer<Player, Double> money;
    private BiConsumer<Player, String> permission;
    private Tasks tasks;
    private Messages messages;
    private BukkitPlatform platform;
    private Engine engine;

    @Override
    public void onEnable() {
        tasks = new Tasks(this);
        messages = new Messages(() -> engine.config().messages, () -> engine.config().main, getLogger());
        platform = new BukkitPlatform(this);
        try {
            Config config = new Config(getDataFolder(), this::getResource);
            engine = new Engine(platform, Storage.open(config.main.section("storage"), getDataFolder()), config, System::currentTimeMillis);
        } catch (Exception | LinkageError error) {
            getLogger().log(Level.SEVERE, "Démarrage impossible, vérifie la configuration et le stockage", error);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        indexHeads();
        getServer().getServicesManager().register(FairySoulsAPI.class, engine, this, ServicePriority.Normal);
        getServer().getPluginManager().registerEvents(new Listeners(this), this);
        Commands commands = new Commands(this);
        getCommand("fairysouls").setExecutor(commands);
        getCommand("fairysouls").setTabCompleter(commands);
        enableIntegrations();
        // Rechargement à chaud : les joueurs sont déjà là.
        for (Player player : Bukkit.getOnlinePlayers())
            join(player);
        // Plus tard : un autre plugin peut encore enregistrer ses propres jeux.
        tasks.global(this::reportTypes);
        getLogger().info(engine.config().souls.size() + " Fairy Soul(s), " + engine.challenges.types().size() + " types de défis.");
    }

    /** Chaque intégration est isolée : si l'une échoue, le reste du plugin continue. */
    private void enableIntegrations() {
        for (var found = ServiceLoader.load(Integration.class, getClassLoader()).iterator(); ; ) {
            String name = "?";
            try {
                if (!found.hasNext())
                    return;
                Integration integration = found.next();
                name = integration.plugin();
                if (!Bukkit.getPluginManager().isPluginEnabled(name) || !engine.config().main.flag("integrations." + name, true))
                    continue;
                integration.enable(this);
                getLogger().info("Intégration " + name + " active.");
            } catch (Exception | LinkageError | ServiceConfigurationError error) {
                getLogger().log(Level.WARNING, "Intégration " + name + " ignorée : version incompatible ?", error);
            }
        }
    }

    @Override
    public void onDisable() {
        if (engine != null)
            engine.shutdown();
    }

    // ---------------------------------------------------------------- pour les intégrations

    public Engine engine() {
        return engine;
    }

    public void owners(Owners provider) {
        owners = provider;
    }

    public void money(BiConsumer<Player, Double> hook) {
        money = hook;
    }

    public void permission(BiConsumer<Player, String> hook) {
        permission = hook;
    }

    /** Charge la progression d'un joueur prêt à jouer. */
    public void join(Player player) {
        UUID id = player.getUniqueId();
        String active = owners.active(id);
        if (active == null)
            return;
        Map<String, String> all = new HashMap<>(owners.all(id, player.getName()));
        all.putIfAbsent(active, player.getName());
        loaded.put(id, Set.copyOf(all.keySet()));
        all.forEach((owner, name) -> engine.load(owner.equals(active) ? id : null, owner, name));
    }

    /** Interrompt le défi et décharge la progression : déconnexion ou changement de profil. */
    public void leave(UUID player) {
        engine.disconnect(player);
        prompts.remove(player);
        recorders.remove(player);
        Set<String> all = loaded.remove(player);
        if (all != null)
            all.forEach(engine::unload);
    }

    // ---------------------------------------------------------------- interne

    Owners owners() {
        return owners;
    }

    BiConsumer<Player, Double> money() {
        return money;
    }

    BiConsumer<Player, String> permission() {
        return permission;
    }

    Tasks tasks() {
        return tasks;
    }

    Messages messages() {
        return messages;
    }

    BukkitPlatform platform() {
        return platform;
    }

    Params main() {
        return engine.config().main;
    }

    Map<UUID, Consumer<String>> prompts() {
        return prompts;
    }

    /** Administrateurs en train de choisir des blocs. */
    Map<UUID, java.util.List<String>> recorders() {
        return recorders;
    }

    /** Fairy Soul posée sur ce bloc, ou null. */
    Soul soulAt(Block block) {
        String id = heads.isEmpty() ? null : heads.get(Heads.key(block));
        return id == null ? null : engine.config().souls.get(id);
    }

    private void indexHeads() {
        Map<String, String> index = new HashMap<>();
        for (Soul soul : engine.config().souls.values())
            if (!soul.location().isEmpty()) {
                String other = index.put(soul.location(), soul.id);
                if (other != null)
                    getLogger().warning("Les Fairy Souls " + other + " et " + soul.id + " sont au même endroit.");
            }
        heads = index;
    }

    /**
     * Refuse un mode de jeu inexistant. Ceux déjà présents avant la modification passent : une erreur ancienne, ou le jeu
     * d'un plugin absent, ne doit pas bloquer tous les autres réglages.
     */
    private void checkTypes(Object before, Object after) {
        java.util.List<String> unknown = engine.challenges.unknown(after);
        engine.challenges.unknown(before).forEach(unknown::remove);
        if (!unknown.isEmpty())
            throw new IllegalArgumentException(unknownTypes(unknown));
    }

    private String unknownTypes(java.util.List<String> unknown) {
        return messages.text("unknown-type", "type", String.join(", ", unknown), "types", String.join(", ", engine.challenges.types()));
    }

    /** Signale les fichiers modifiés à la main qui citent un mode de jeu inexistant. */
    private void reportTypes() {
        for (Soul soul : engine.config().souls.values()) {
            java.util.List<String> unknown = engine.challenges.unknown(soul.raw());
            if (!unknown.isEmpty())
                platform.alert("souls/" + soul.id + ".yml : " + org.bukkit.ChatColor.stripColor(unknownTypes(unknown)));
        }
        java.util.List<String> unknown = engine.challenges.unknown(engine.config().categories.raw());
        if (!unknown.isEmpty())
            platform.alert("categories.yml : " + org.bukkit.ChatColor.stripColor(unknownTypes(unknown)));
    }

    void save(Soul soul) throws IOException {
        Soul old = engine.config().souls.get(soul.id);
        checkTypes(old == null ? null : old.raw(), soul.raw());
        engine.config().save(soul);
        indexHeads();
        place(soul);
    }

    void delete(Soul soul) throws IOException {
        engine.config().delete(soul);
        indexHeads();
        removeHead(soul.location());
    }

    void removeHead(String key) {
        Location location = Heads.location(key);
        if (location != null)
            tasks.at(location, () -> {
                if (location.getBlock().getType().name().startsWith("PLAYER_"))
                    location.getBlock().setType(org.bukkit.Material.AIR);
            });
    }

    /** Écrit un seul réglage : la configuration de Bukkit garde les commentaires du fichier. */
    synchronized void saveFile(String name, Map<String, Object> root, java.util.List<String> changed) throws IOException {
        if (name.equals("categories.yml"))
            checkTypes(engine.config().categories.raw(), root);
        java.io.File file = new java.io.File(getDataFolder(), name);
        java.io.File temporary = new java.io.File(getDataFolder(), name + ".tmp");
        var yaml = new org.bukkit.configuration.file.YamlConfiguration();
        // Séparateur impossible à taper : une clé peut contenir un point.
        yaml.options().pathSeparator('\u0001').width(1000);
        try {
            yaml.load(file);
        } catch (org.bukkit.configuration.InvalidConfigurationException invalid) {
            throw new IOException(name + " : " + invalid.getMessage(), invalid);
        }
        // Une liste s'écrit en entier : on s'arrête à la première rencontrée.
        java.util.List<String> path = new java.util.ArrayList<>();
        Object value = root;
        for (String key : changed) {
            if (!(value instanceof Map<?, ?> map))
                break;
            path.add(key);
            value = map.get(key);
        }
        yaml.set(String.join("\u0001", path), value);
        yaml.save(temporary);
        java.nio.file.Files.move(temporary.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        engine.config(new Config(getDataFolder(), this::getResource));
    }

    /** Recharge les réglages. Le stockage et les intégrations demandent un redémarrage. */
    void reload() throws IOException {
        engine.config(new Config(getDataFolder(), this::getResource));
        indexHeads();
        placeAll();
        reportTypes();
    }

    void placeAll() {
        engine.config().souls.values().forEach(this::place);
    }

    private void place(Soul soul) {
        if (soul.location().isEmpty() || !soul.enabled())
            return;
        Location location = Heads.location(soul.location());
        if (location == null) {
            getLogger().warning("Fairy Soul " + soul.id + " : lieu introuvable, " + soul.location());
            return;
        }
        if (!soul.texture().isEmpty() && Heads.skin(soul.texture()) == null)
            getLogger().warning("Fairy Soul " + soul.id + " : texture illisible, il faut une valeur base64 ou un lien textures.minecraft.net");
        tasks.at(location, () -> Heads.place(location, soul.texture()));
    }
}

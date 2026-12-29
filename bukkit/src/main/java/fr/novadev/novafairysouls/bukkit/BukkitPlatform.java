package fr.novadev.novafairysouls.bukkit;

import fr.novadev.novafairysouls.api.Challenge;
import fr.novadev.novafairysouls.api.Params;
import fr.novadev.novafairysouls.core.Platform;
import fr.novadev.novafairysouls.core.Session;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Statistic;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

/** Le cœur vu par Bukkit : grilles en coffres, textes, récompenses. */
final class BukkitPlatform implements Platform {

    private final FairySouls plugin;
    private final Map<UUID, Menu> grids = new ConcurrentHashMap<>();
    private final Map<UUID, BossBar> bars = new ConcurrentHashMap<>();
    /** Joueurs qui ont fermé leur grille : ne pas la rouvrir de force, seulement quand ils recliquent sur la tête. */
    private final Set<UUID> hidden = ConcurrentHashMap.newKeySet();

    BukkitPlatform(FairySouls plugin) {
        this.plugin = plugin;
    }

    @Override
    public String owner(UUID player) {
        return plugin.owners().active(player);
    }

    @Override
    public void run(UUID player, Runnable task, Runnable offline) {
        plugin.tasks().player(Bukkit.getPlayer(player), task, offline);
    }

    @Override
    public boolean condition(UUID id, Params condition) {
        Player player = Bukkit.getPlayer(id);
        String name = condition.text("name", "");
        if (player == null)
            return false;
        switch (condition.text("type", "").toLowerCase(Locale.ROOT)) {
            case "permission":
                return player.hasPermission(name);
            case "level":
                return player.getLevel() >= condition.number("value", 1);
            case "world":
                return condition.texts("name").contains(player.getWorld().getName());
            case "statistic":
                try {
                    Statistic statistic = Statistic.valueOf(name.toUpperCase(Locale.ROOT));
                    String target = condition.text("target", "").toUpperCase(Locale.ROOT);
                    int value = statistic.getType() == Statistic.Type.UNTYPED ? player.getStatistic(statistic)
                            : statistic.getType() == Statistic.Type.ENTITY ? player.getStatistic(statistic, EntityType.valueOf(target))
                            : player.getStatistic(statistic, Material.valueOf(target));
                    return value >= condition.number("value", 1);
                } catch (IllegalArgumentException invalid) {
                    plugin.getLogger().warning("Condition invalide " + condition.raw() + " : " + invalid.getMessage());
                    return false;
                }
            default:
                plugin.getLogger().warning("Type de condition inconnu : " + condition.raw());
                return false;
        }
    }

    // ---------------------------------------------------------------- grille

    void show(UUID player) {
        hidden.remove(player);
    }

    /** Vrai si le joueur a lui-même fermé la grille de son défi. */
    boolean closedByPlayer(UUID player, Menu menu) {
        if (!grids.remove(player, menu))
            return false;
        hidden.add(player);
        return true;
    }

    @Override
    public void render(Session session) {
        Player player = Bukkit.getPlayer(session.player);
        Challenge challenge = session.challenge();
        if (player == null || hidden.contains(session.player))
            return;
        if (challenge.size() == 0) {
            if (grids.remove(session.player) != null)
                player.closeInventory();
            return;
        }
        Menu menu = grids.get(session.player);
        boolean open = menu != null && menu.getInventory().getSize() == challenge.size();
        if (!open)
            menu = new Menu(plugin.messages().text("menu.game", "soul", session.soul.name(), "type", "@types." + session.type()), challenge.size(), true);
        for (int slot = 0; slot < challenge.size(); slot++)
            menu.getInventory().setItem(slot, item(challenge.cell(slot)));
        if (!open) {
            grids.put(session.player, menu);
            menu.open(player);
        }
    }

    private ItemStack item(Challenge.Cell cell) {
        String symbol = cell == null ? "border" : cell.symbol;
        int colon = symbol.indexOf(':');
        String name = colon < 0 ? symbol : symbol.substring(0, colon);
        int index = colon < 0 ? 0 : Integer.parseInt(symbol.substring(colon + 1));
        List<String> materials = plugin.main().texts("symbols." + name);
        Material material = materials.isEmpty() ? null : Material.matchMaterial(materials.get(index % materials.size()));
        if (material == Material.AIR)
            return null;
        boolean named = cell != null && cell.label == null && plugin.engine().config().messages.get("cells." + name) != null;
        String label = named ? plugin.messages().text("cells." + name) : cell == null || cell.label == null ? " " : Messages.color(cell.label);
        return Menu.item(material == null ? Material.STONE : material, cell == null ? 1 : cell.amount, label, null);
    }

    @Override
    public void time(Session session, long left) {
        if (left < 0 || !plugin.main().flag("effects.bossbar", true))
            return;
        BossBar bar = bars.computeIfAbsent(session.player, id -> {
            BossBar created = Bukkit.createBossBar("", BarColor.PURPLE, BarStyle.SOLID);
            Player player = Bukkit.getPlayer(id);
            if (player != null)
                created.addPlayer(player);
            return created;
        });
        bar.setTitle(plugin.messages().text("bossbar", "seconds", (left + 999) / 1000, "soul", session.soul.name()));
        bar.setProgress(Math.max(0, Math.min(1, (double) left / session.limit)));
    }

    @Override
    public void close(Session session) {
        hidden.remove(session.player);
        BossBar bar = bars.remove(session.player);
        if (bar != null)
            bar.removeAll();
        Player player = Bukkit.getPlayer(session.player);
        if (grids.remove(session.player) != null && player != null)
            player.closeInventory();
    }

    @Override
    public void feedback(UUID id, Challenge.Text text) {
        Player player = Bukkit.getPlayer(id);
        if (player != null)
            plugin.messages().feedback(player, text);
    }

    // ---------------------------------------------------------------- récompenses

    @Override
    public void reward(UUID id, Params reward, Object[] args) {
        Player player = Bukkit.getPlayer(id);
        if (player == null)
            throw new IllegalStateException("joueur absent");
        switch (reward.text("type", "").toLowerCase(Locale.ROOT)) {
            case "command":
                for (String command : reward.texts("value")) {
                    String line = replace(command, player, args);
                    plugin.tasks().global(() -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), line));
                }
                break;
            case "message":
                for (String line : reward.texts("value"))
                    player.sendMessage(Messages.color(replace(line, player, args)));
                break;
            case "money":
                if (plugin.money() == null)
                    throw new IllegalStateException("Vault et un plugin d'économie sont nécessaires");
                plugin.money().accept(player, reward.decimal("value", 0));
                break;
            case "permission":
                if (plugin.permission() == null)
                    throw new IllegalStateException("Vault et un plugin de permissions sont nécessaires");
                plugin.permission().accept(player, reward.text("value", ""));
                break;
            case "xp":
                if (reward.flag("levels", false))
                    player.giveExpLevels(reward.number("value", 0));
                else
                    player.giveExp(reward.number("value", 0));
                break;
            case "item":
                ItemStack item = Bukkit.getItemFactory().createItemStack(reward.text("value", "stone"));
                if (reward.get("name") != null || reward.get("lore") != null)
                    Menu.name(item, reward.get("name") == null ? null : Messages.color(replace(reward.text("name", ""), player, args)),
                            reward.texts("lore").stream().map(line -> Messages.color(replace(line, player, args))).toList());
                for (int left = Math.max(1, reward.number("amount", 1)); left > 0; left -= item.getMaxStackSize()) {
                    ItemStack stack = item.clone();
                    stack.setAmount(Math.min(left, item.getMaxStackSize()));
                    // Inventaire plein : l'objet tombe aux pieds du joueur au lieu d'être perdu.
                    for (ItemStack rest : player.getInventory().addItem(stack).values())
                        player.getWorld().dropItemNaturally(player.getLocation(), rest);
                }
                break;
            default:
                throw new IllegalArgumentException("type de récompense inconnu");
        }
    }

    private static String replace(String text, Player player, Object[] args) {
        text = text.replace("{player}", player.getName()).replace("{uuid}", player.getUniqueId().toString());
        for (int i = 0; i + 1 < args.length; i += 2)
            text = text.replace("{" + args[i] + "}", String.valueOf(args[i + 1]));
        return text;
    }

    @Override
    public void event(UUID id, String type, String soul, String value) {
        Player player = Bukkit.getPlayer(id);
        if (player == null)
            return;
        if (type.equals("START")) {
            Session started = plugin.engine().session(id);
            plugin.tasks().repeat(player, () -> {
                if (plugin.engine().session(id) != started)
                    return false;
                plugin.engine().tick(started);
                return true;
            });
        }
        Bukkit.getPluginManager().callEvent(new FairySoulEvent(player, FairySoulEvent.Type.valueOf(type), soul, value));
    }

    @Override
    public void save(UUID id) {
        Player player = Bukkit.getPlayer(id);
        if (player != null)
            player.saveData();
    }

    @Override
    public void alert(String message) {
        plugin.getLogger().warning(message);
        for (Player player : Bukkit.getOnlinePlayers())
            if (player.hasPermission("novafairysouls.admin"))
                player.sendMessage(plugin.messages().text("prefix") + "§c" + message);
    }

    @Override
    public void error(String message, Throwable error) {
        plugin.getLogger().log(Level.SEVERE, message, error);
    }
}

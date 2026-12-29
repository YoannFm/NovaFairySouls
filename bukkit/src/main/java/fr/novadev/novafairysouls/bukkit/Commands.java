package fr.novadev.novafairysouls.bukkit;

import fr.novadev.novafairysouls.api.FairySoulsAPI.HistoryEntry;
import fr.novadev.novafairysouls.api.FairySoulsAPI.Rank;
import fr.novadev.novafairysouls.api.FairySoulsAPI.Stats;
import fr.novadev.novafairysouls.core.Engine;
import fr.novadev.novafairysouls.core.Soul;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Level;

final class Commands implements TabExecutor {

    private static final List<String> PLAYER = List.of("menu", "stats", "top", "history", "abandon");
    private static final List<String> ADMIN = List.of("admin", "redeliver", "create", "delete", "edit", "list", "place", "texture", "give", "reset", "stat", "reload");

    private final FairySouls plugin;
    private final Messages messages;
    private final Menus menus;
    private final Admin admins;

    Commands(FairySouls plugin) {
        this.plugin = plugin;
        this.messages = plugin.messages();
        this.menus = new Menus(plugin);
        this.admins = new Admin(plugin);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String action = args.length == 0 ? "menu" : args[0].toLowerCase(Locale.ROOT);
        boolean admin = sender.hasPermission("novafairysouls.admin");
        if (ADMIN.contains(action) && !admin) {
            messages.send(sender, "no-permission");
            return true;
        }
        try {
            if (!run(sender, action, args, admin))
                messages.lines(admin ? "help-admin" : "help").forEach(sender::sendMessage);
        } catch (IOException error) {
            plugin.getLogger().log(Level.SEVERE, "/fairysouls " + String.join(" ", args), error);
            messages.send(sender, "command-error", "error", error.getMessage());
        } catch (RuntimeException invalid) {
            messages.send(sender, "command-error", "error", invalid.getMessage());
        }
        return true;
    }

    /** Faux si la commande est mal écrite. */
    private boolean run(CommandSender sender, String action, String[] args, boolean admin) throws IOException {
        Engine engine = plugin.engine();
        Player player = sender instanceof Player self ? self : null;
        Soul soul = args.length > 1 ? engine.config().souls.get(args[1].toLowerCase(Locale.ROOT)) : null;
        switch (action) {
            case "menu":
                if (player != null)
                    menus.main(player);
                return player != null;
            case "abandon":
                if (player != null)
                    engine.abandon(player.getUniqueId());
                return player != null;
            case "history":
                if (player != null)
                    history(player);
                return player != null;
            case "stats":
                if (args.length > 1 && admin) {
                    OfflinePlayer target = target(sender, args[1]);
                    if (target != null)
                        engine.adminStats(owner(target), stats -> reply(sender, () -> showStats(sender, args[1], stats)));
                    return true;
                }
                if (player == null)
                    return false;
                Stats own = engine.getStats(player.getUniqueId());
                if (own == null)
                    messages.send(player, "loading");
                else
                    showStats(player, player.getName(), own);
                return true;
            case "top":
                String value = args.length > 1 ? args[1].toLowerCase(Locale.ROOT) : "collected";
                engine.getTop(value, plugin.main().number("top-size", 10), ranks -> reply(sender, () -> showTop(sender, value, ranks)));
                return true;
            case "admin":
                if (player != null)
                    admins.hub(player);
                return player != null;
            case "list":
                if (player != null)
                    admins.souls(player, 0);
                else
                    engine.config().souls.values().forEach(s -> sender.sendMessage(s.id + " | " + s.category() + " | " + s.difficulty() + " | " + s.location()));
                return true;
            case "reload":
                plugin.reload();
                messages.send(sender, "reloaded", "count", engine.config().souls.size());
                return true;
            case "create":
                if (player == null || args.length < 2)
                    return false;
                admins.create(player, args[1], args.length > 2 ? args[2] : "");
                return true;
            case "give":
            case "redeliver":
            case "reset":
            case "stat":
                return manage(sender, action, args);
            default:
                break;
        }
        if (!ADMIN.contains(action) || args.length < 2)
            return false;
        if (soul == null) {
            messages.send(sender, "unknown-soul", "id", args[1]);
            return true;
        }
        switch (action) {
            case "delete":
                if (args.length < 3 || !args[2].equalsIgnoreCase("confirm")) {
                    messages.send(sender, "delete-confirm", "id", soul.id);
                    return true;
                }
                plugin.delete(soul);
                messages.send(sender, "deleted", "id", soul.id);
                return true;
            case "place":
                if (player == null)
                    return false;
                String location = admins.freeBlock(player, soul);
                if (location != null)
                    admins.move(player, soul, location, () -> messages.send(sender, "saved", "id", soul.id));
                return true;
            case "texture":
                if (args.length < 3)
                    return false;
                if (Heads.skin(args[2]) == null) {
                    messages.send(sender, "texture-invalid");
                    return true;
                }
                admins.set(soul, List.of("texture"), args[2]);
                messages.send(sender, "saved", "id", soul.id);
                return true;
            default: // edit
                if (args.length >= 4) {
                    admins.set(soul, List.of(args[2].split("\\.")), Admin.parse(String.join(" ", Arrays.copyOfRange(args, 3, args.length))));
                    messages.send(sender, "saved", "id", soul.id);
                } else if (player != null) {
                    admins.soul(player, soul.id);
                } else {
                    return false;
                }
                return true;
        }
    }

    /** give &lt;joueur&gt; &lt;soul&gt; [rewards], reset &lt;joueur&gt; &lt;soul|all&gt;, stat &lt;joueur&gt; &lt;nom&gt; &lt;valeur&gt; */
    private boolean manage(CommandSender sender, String action, String[] args) {
        if (args.length < (action.equals("stat") ? 4 : 3))
            return false;
        OfflinePlayer target = target(sender, args[1]);
        if (target == null)
            return true;
        if (action.equals("stat")) {
            if (plugin.engine().getStats(target.getUniqueId()) == null) {
                messages.send(sender, "unknown-player", "player", args[1]);
                return true;
            }
            plugin.engine().addStat(target.getUniqueId(), args[2], Long.parseLong(args[3]));
            messages.send(sender, "done");
            return true;
        }
        boolean all = action.equals("reset") && args[2].equalsIgnoreCase("all");
        String id = args[2].toLowerCase(Locale.ROOT);
        Soul soul = plugin.engine().config().souls.get(id);
        // Une soul supprimée peut encore être effacée de la progression.
        if (!all && soul == null && !action.equals("reset")) {
            messages.send(sender, "unknown-soul", "id", args[2]);
            return true;
        }
        if (action.equals("redeliver"))
            plugin.engine().adminRedeliver(target.getUniqueId(), owner(target), id, given -> reply(sender, () -> messages.send(sender, given ? "done" : "nothing-blocked")));
        else if (action.equals("reset"))
            plugin.engine().adminReset(owner(target), all ? null : id, () -> reply(sender, () -> messages.send(sender, "done")));
        else
            plugin.engine().adminGive(target.getUniqueId(), owner(target), soul, args.length > 3 && args[3].equalsIgnoreCase("rewards"),
                    given -> reply(sender, () -> messages.send(sender, given ? "done" : "already-has")));
        return true;
    }

    private String owner(OfflinePlayer target) {
        String active = target.isOnline() ? plugin.owners().active(target.getUniqueId()) : null;
        return active != null ? active : plugin.owners().selected(target.getUniqueId());
    }

    /** Joueur connecté, ou déjà venu. Null, avec un message, s'il est inconnu. */
    @SuppressWarnings("deprecation")
    private OfflinePlayer target(CommandSender sender, String name) {
        Player online = Bukkit.getPlayerExact(name);
        OfflinePlayer target = online != null ? online : Bukkit.getOfflinePlayer(name);
        if (online == null && !target.hasPlayedBefore()) {
            messages.send(sender, "unknown-player", "player", name);
            return null;
        }
        return target;
    }

    /** Les données arrivent du thread de stockage : répondre sur celui du destinataire. */
    private void reply(CommandSender sender, Runnable task) {
        if (sender instanceof Player player)
            plugin.tasks().player(player, task, () -> { });
        else
            plugin.tasks().global(task);
    }

    private void showStats(CommandSender to, String name, Stats stats) {
        Object[] values = Menus.stats(stats);
        Object[] args = Arrays.copyOf(values, values.length + 2);
        args[values.length] = "player";
        args[values.length + 1] = name;
        messages.lines("stats", args).forEach(to::sendMessage);
    }

    private void showTop(CommandSender to, String value, List<Rank> ranks) {
        to.sendMessage(messages.text("top-title", "value", value));
        if (ranks.isEmpty())
            to.sendMessage(messages.text("top-empty"));
        boolean time = value.startsWith("best") || value.endsWith(":best");
        int total = (int) plugin.engine().config().souls.values().stream().filter(Soul::enabled).count();
        for (int i = 0; i < ranks.size(); i++) {
            Rank rank = ranks.get(i);
            to.sendMessage(messages.text(value.equals("collected") ? "top-line-collected" : "top-line", "rank", i + 1, "name", rank.name,
                    "value", time ? Engine.seconds(rank.value) + " s" : rank.value,
                    "percentage", total == 0 ? 0 : Math.min(100, rank.value * 100 / total)));
        }
    }

    private void history(Player player) {
        UUID id = player.getUniqueId();
        List<HistoryEntry> entries = plugin.engine().getHistory(id);
        player.sendMessage(messages.text("history-title"));
        if (entries.isEmpty())
            player.sendMessage(messages.text("top-empty"));
        SimpleDateFormat date = new SimpleDateFormat(plugin.main().text("date-format", "dd/MM/yyyy HH:mm"));
        for (HistoryEntry entry : entries.subList(0, Math.min(entries.size(), plugin.main().number("history-size", 10)))) {
            Soul soul = plugin.engine().config().souls.get(entry.soul);
            player.sendMessage(messages.text("history-line", "date", date.format(new Date(entry.at)), "soul", soul == null ? entry.soul : soul.name(),
                    "result", "@results." + entry.result, "time", Engine.seconds(entry.millis), "score", entry.score));
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        boolean admin = sender.hasPermission("novafairysouls.admin");
        List<String> out = new ArrayList<>();
        String action = args[0].toLowerCase(Locale.ROOT);
        if (args.length == 1) {
            out.addAll(PLAYER);
            if (admin)
                out.addAll(ADMIN);
        } else if (args.length == 2 && action.equals("top")) {
            out.addAll(List.of("collected", "wins", "best"));
            plugin.engine().challenges.types().forEach(type -> out.addAll(List.of("game:" + type + ":wins", "game:" + type + ":best")));
        } else if (admin) {
            boolean onPlayer = List.of("give", "redeliver", "reset", "stat", "stats").contains(action);
            if (args.length == 2 && onPlayer)
                return null;
            if (args.length == 2 && ADMIN.contains(action) && !action.equals("create") || args.length == 3 && List.of("give", "redeliver", "reset").contains(action))
                out.addAll(plugin.engine().getSouls());
            if (args.length == 3 && action.equals("reset"))
                out.add("all");
            if (args.length == 3 && action.equals("delete"))
                out.add("confirm");
            Soul edited = action.equals("edit") ? plugin.engine().config().souls.get(args[1].toLowerCase(Locale.ROOT)) : null;
            if (args.length == 3 && edited != null) {
                out.addAll(List.of("name", "enabled", "category", "difficulty"));
                for (int i = 0; i < edited.params().list("challenges").size(); i++)
                    out.add("challenges." + i + ".type");
            }
            if (args.length == 4 && edited != null && args[2].matches("challenges\\.\\d+\\.type"))
                out.addAll(plugin.engine().challenges.types());
            if (args.length == 4 && action.equals("give"))
                out.add("rewards");
        }
        out.removeIf(text -> !text.startsWith(args[args.length - 1].toLowerCase(Locale.ROOT)));
        return out;
    }
}

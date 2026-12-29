package fr.novadev.novafairysouls.bukkit;

import fr.novadev.novafairysouls.api.FairySoulsAPI.Stats;
import fr.novadev.novafairysouls.api.Params;
import fr.novadev.novafairysouls.core.Config;
import fr.novadev.novafairysouls.core.Engine;
import fr.novadev.novafairysouls.core.Soul;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Menus de collection des joueurs. */
final class Menus {

    private static final int PAGE = 45;

    private final FairySouls plugin;
    private final Messages messages;

    Menus(FairySouls plugin) {
        this.plugin = plugin;
        this.messages = plugin.messages();
    }

    /** Catégories, ou directement les souls s'il n'y en a qu'une. */
    void main(Player player) {
        Config config = plugin.engine().config();
        Map<String, Integer> totals = config.categoryTotals();
        if (totals.size() < 2) {
            list(player, null, 0);
            return;
        }
        List<ItemStack> items = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (String category : totals.keySet()) {
            Stats stats = plugin.engine().getCategoryStats(player.getUniqueId(), category);
            if (stats == null) {
                messages.send(player, "loading");
                return;
            }
            Params info = config.categories.section(category);
            Material material = Material.matchMaterial(info.text("material", "CHEST"));
            items.add(Menu.item(material == null ? Material.CHEST : material, 1, Messages.color(info.text("name", "&d" + category)),
                    messages.lines("menu.category-lore", stats(stats))));
            actions.add(() -> list(player, category, 0));
        }
        page(player, messages.text("menu.title"), items, actions, 0, next -> main(player), null);
    }

    static Object[] stats(Stats stats) {
        return new Object[]{"collected", stats.collected, "total", stats.total, "remaining", stats.remaining(), "percentage", stats.percentage(),
                "wins", stats.wins, "attempts", stats.attempts, "losses", stats.losses, "best", Engine.seconds(stats.bestMillis),
                "average", Engine.seconds(stats.wins == 0 ? 0 : stats.totalMillis / stats.wins)};
    }

    /** @param category null pour toutes */
    void list(Player player, String category, int page) {
        Engine engine = plugin.engine();
        var collected = engine.getCollected(player.getUniqueId());
        List<ItemStack> items = new ArrayList<>();
        List<Runnable> actions = new ArrayList<>();
        for (Soul soul : engine.config().souls.values()) {
            if (!soul.enabled() || category != null && !soul.category().equals(category))
                continue;
            boolean has = collected.contains(soul.id);
            Material missing = Material.matchMaterial(plugin.main().text("menu.missing-material", "GRAY_DYE"));
            Object[] args = {"soul", soul.name(), "id", soul.id, "category", soul.category(), "difficulty", soul.difficulty(),
                    "location", soul.location(), "enabled", soul.enabled(),
                    "attempts", engine.value(player.getUniqueId(), "attempts:" + soul.id),
                    "best", Engine.seconds(engine.value(player.getUniqueId(), "best:" + soul.id))};
            String kind = has ? "menu.collected" : "menu.missing";
            items.add(Menu.name(has ? Heads.item(soul.texture()) : new ItemStack(missing == null ? Material.GRAY_DYE : missing),
                    messages.text(kind + "-name", args), messages.lines(kind + "-lore", args)));
        }
        page(player, messages.text("menu.title"), items, actions, page, next -> list(player, category, next),
                engine.config().categoryTotals().size() > 1 ? () -> main(player) : null);
    }

    private void page(Player player, String title, List<ItemStack> items, List<Runnable> actions, int page, Consumer<Integer> turn, Runnable back) {
        Menu menu = new Menu(title, 54, false);
        for (int i = page * PAGE; i < Math.min(items.size(), (page + 1) * PAGE); i++) {
            Runnable action = i < actions.size() ? actions.get(i) : null;
            menu.set(i % PAGE, items.get(i), action == null ? null : click -> action.run());
        }
        if (page > 0)
            menu.set(48, Menu.item(Material.ARROW, 1, messages.text("menu.previous"), null), click -> turn.accept(page - 1));
        if ((page + 1) * PAGE < items.size())
            menu.set(50, Menu.item(Material.ARROW, 1, messages.text("menu.next"), null), click -> turn.accept(page + 1));
        if (back != null)
            menu.set(45, Menu.item(Material.OAK_DOOR, 1, messages.text("menu.back"), null), click -> back.run());
        menu.open(player);
    }
}

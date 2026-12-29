package fr.novadev.novafairysouls.bukkit;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** Menu en coffre : un objet et une action par case. */
final class Menu implements InventoryHolder {

    private final Map<Integer, Consumer<ClickType>> actions = new HashMap<>();
    private final Inventory inventory;
    /** Vrai pour la grille d'un défi. */
    final boolean game;

    Menu(String title, int size, boolean game) {
        this.game = game;
        this.inventory = Bukkit.createInventory(this, size, title);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    void set(int slot, ItemStack item, Consumer<ClickType> action) {
        inventory.setItem(slot, item);
        if (action == null)
            actions.remove(slot);
        else
            actions.put(slot, action);
    }

    void click(int slot, ClickType click) {
        Consumer<ClickType> action = actions.get(slot);
        if (action != null)
            action.accept(click);
    }

    void open(Player player) {
        player.openInventory(inventory);
    }

    static ItemStack item(Material material, int amount, String name, List<String> lore) {
        return name(new ItemStack(material, Math.max(1, Math.min(64, amount))), name, lore);
    }

    static ItemStack name(ItemStack item, String name, List<String> lore) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null)
            return item;
        meta.setDisplayName(name);
        meta.setLore(lore);
        meta.addItemFlags(ItemFlag.values());
        item.setItemMeta(meta);
        return item;
    }
}

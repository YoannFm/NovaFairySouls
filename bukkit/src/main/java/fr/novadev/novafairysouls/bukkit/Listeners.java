package fr.novadev.novafairysouls.bukkit;

import fr.novadev.novafairysouls.api.Challenge;
import fr.novadev.novafairysouls.core.Session;
import fr.novadev.novafairysouls.core.Soul;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

final class Listeners implements Listener {

    private final FairySouls plugin;

    Listeners(FairySouls plugin) {
        this.plugin = plugin;
    }

    /** Tous les mondes sont chargés, même ceux des plugins de mondes. */
    @EventHandler
    public void onLoad(ServerLoadEvent event) {
        plugin.placeAll();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        plugin.join(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        plugin.leave(event.getPlayer().getUniqueId());
    }

    /** Même si une protection de spawn a annulé le clic : les têtes sont justement au spawn. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        if (block == null || event.getAction() == Action.PHYSICAL)
            return;
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        Soul soul = plugin.soulAt(block);
        boolean second = event.getHand() == EquipmentSlot.OFF_HAND;
        List<String> recorded = plugin.recorders().get(id);
        if (recorded != null) {
            event.setCancelled(true);
            if (!second && !recorded.contains(Heads.key(block))) {
                recorded.add(Heads.key(block));
                plugin.messages().send(player, "editor.recorded", "count", recorded.size(), "block", Heads.key(block));
            }
            return;
        }
        if (soul != null) {
            event.setCancelled(true);
            if (!second && player.hasPermission("novafairysouls.use")) {
                plugin.platform().show(id);
                plugin.engine().start(id, soul);
            }
        } else if (plugin.engine().session(id) != null && !second) {
            boolean[] used = {false};
            plugin.engine().act(id, challenge -> used[0] = challenge.block(Heads.key(block)));
            if (used[0])
                event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onChat(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        UUID id = player.getUniqueId();
        String text = event.getMessage();
        Consumer<String> prompt = plugin.prompts().remove(id);
        Runnable task;
        if (prompt != null) {
            task = () -> prompt.accept(text);
        } else {
            Session session = plugin.engine().session(id);
            if (session == null)
                return;
            if (text.trim().equalsIgnoreCase(plugin.main().text("abandon-word", "abandonner"))) {
                task = () -> plugin.engine().abandon(id);
            } else {
                Challenge challenge = session.challenge();
                if (challenge == null || !challenge.chat())
                    return;
                task = () -> plugin.engine().act(id, current -> {
                    if (current == challenge)
                        current.answer(text);
                });
            }
        }
        event.setCancelled(true);
        plugin.tasks().player(player, task, () -> { });
    }

    // ---------------------------------------------------------------- menus

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof Menu menu) || !(event.getWhoClicked() instanceof Player player))
            return;
        event.setCancelled(true);
        int slot = event.getRawSlot();
        if (slot < 0 || slot >= menu.getInventory().getSize())
            return;
        // Au tick suivant : ouvrir ou fermer un menu pendant l'événement est interdit.
        plugin.tasks().player(player, () -> {
            if (player.getOpenInventory().getTopInventory().getHolder() != menu)
                return;
            if (menu.game)
                plugin.engine().click(player.getUniqueId(), slot);
            else
                menu.click(slot, event.getClick());
        }, () -> { });
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof Menu)
            event.setCancelled(true);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        Session session = plugin.engine().session(id);
        if (session == null || !(event.getInventory().getHolder() instanceof Menu menu) || !menu.game
                || !plugin.platform().closedByPlayer(id, menu))
            return;
        if (session.closeAbandons())
            plugin.engine().abandon(id);
        else
            plugin.messages().send(event.getPlayer(), "menu-closed");
    }

    // ---------------------------------------------------------------- protection des têtes

    private void protect(Cancellable event, Block block) {
        if (plugin.soulAt(block) != null)
            event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onBreak(BlockBreakEvent event) {
        protect(event, event.getBlock());
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onFlow(BlockFromToEvent event) {
        protect(event, event.getToBlock());
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onChange(EntityChangeBlockEvent event) {
        protect(event, event.getBlock());
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onExtend(BlockPistonExtendEvent event) {
        piston(event, event.getBlocks());
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onRetract(BlockPistonRetractEvent event) {
        piston(event, event.getBlocks());
    }

    private void piston(Cancellable event, List<Block> blocks) {
        for (Block block : blocks)
            protect(event, block);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(block -> plugin.soulAt(block) != null);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(block -> plugin.soulAt(block) != null);
    }
}

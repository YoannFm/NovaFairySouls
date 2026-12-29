package fr.novadev.novafairysouls.bukkit;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Planification commune à Spigot, Paper et Folia. Folia passe par la réflexion : ce jar est compilé contre Spigot. */
final class Tasks {

    private static final String SCHEDULER = "io.papermc.paper.threadedregions.scheduler.";
    private static final boolean FOLIA = exists("io.papermc.paper.threadedregions.RegionizedServer");

    private final Plugin plugin;

    Tasks(Plugin plugin) {
        this.plugin = plugin;
    }

    private static boolean exists(String name) {
        try {
            Class.forName(name);
            return true;
        } catch (ClassNotFoundException absent) {
            return false;
        }
    }

    /** Sur le thread du joueur, ou {@code offline} s'il est parti ou si le plugin s'arrête. */
    void player(Player player, Runnable task, Runnable offline) {
        if (player == null || !plugin.isEnabled()) {
            offline.run();
        } else if (FOLIA) {
            Object scheduled = call(SCHEDULER + "EntityScheduler", "run", entity(player),
                    new Class<?>[]{Plugin.class, Consumer.class, Runnable.class}, plugin, (Consumer<Object>) ignored -> task.run(), offline);
            if (scheduled == null)
                offline.run();
        } else {
            Bukkit.getScheduler().runTask(plugin, () -> (player.isOnline() ? task : offline).run());
        }
    }

    /** Toutes les deux ticks sur le thread du joueur, tant que {@code task} renvoie vrai. */
    void repeat(Player player, BooleanSupplier task) {
        if (FOLIA) {
            call(SCHEDULER + "EntityScheduler", "runAtFixedRate", entity(player),
                    new Class<?>[]{Plugin.class, Consumer.class, Runnable.class, long.class, long.class}, plugin, (Consumer<Object>) scheduled -> {
                        if (!task.getAsBoolean())
                            call(SCHEDULER + "ScheduledTask", "cancel", scheduled, new Class<?>[0]);
                    }, null, 2L, 2L);
        } else {
            Bukkit.getScheduler().runTaskTimer(plugin, scheduled -> {
                if (!task.getAsBoolean())
                    scheduled.cancel();
            }, 2, 2);
        }
    }

    /** Sur le thread qui possède ce lieu. */
    void at(Location location, Runnable task) {
        if (FOLIA)
            call(SCHEDULER + "RegionScheduler", "run", call(Bukkit.class.getName(), "getRegionScheduler", null, new Class<?>[0]),
                    new Class<?>[]{Plugin.class, Location.class, Consumer.class}, plugin, location, (Consumer<Object>) ignored -> task.run());
        else
            Bukkit.getScheduler().runTask(plugin, task);
    }

    /** Thread principal, ou global sous Folia : console et commandes. */
    void global(Runnable task) {
        if (!plugin.isEnabled())
            return;
        if (FOLIA)
            call(SCHEDULER + "GlobalRegionScheduler", "run", call(Bukkit.class.getName(), "getGlobalRegionScheduler", null, new Class<?>[0]),
                    new Class<?>[]{Plugin.class, Consumer.class}, plugin, (Consumer<Object>) ignored -> task.run());
        else if (Bukkit.isPrimaryThread())
            task.run();
        else
            Bukkit.getScheduler().runTask(plugin, task);
    }

    private static Object entity(Player player) {
        return call(Entity.class.getName(), "getScheduler", player, new Class<?>[0]);
    }

    private static Object call(String type, String method, Object target, Class<?>[] types, Object... args) {
        try {
            return Class.forName(type).getMethod(method, types).invoke(target, args);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Folia : " + method, error);
        }
    }
}

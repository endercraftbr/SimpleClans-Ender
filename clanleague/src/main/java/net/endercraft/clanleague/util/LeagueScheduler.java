package net.endercraft.clanleague.util;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Method;
import java.util.logging.Level;

/**
 * Runs work on the server thread on both Bukkit/Paper and Folia.
 * On Folia the legacy {@code BukkitScheduler} throws, so the global region scheduler is used instead.
 */
public final class LeagueScheduler {

    private static final boolean FOLIA = detectFolia();

    private LeagueScheduler() {
    }

    public static boolean isFolia() {
        return FOLIA;
    }

    public static void runSync(Plugin plugin, Runnable task) {
        if (!plugin.isEnabled()) {
            return;
        }
        if (FOLIA) {
            try {
                Object scheduler = Bukkit.getServer().getClass().getMethod("getGlobalRegionScheduler")
                        .invoke(Bukkit.getServer());
                Class<?> type = Class.forName("io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler");
                Method execute = type.getMethod("execute", Plugin.class, Runnable.class);
                execute.invoke(scheduler, plugin, task);
            } catch (ReflectiveOperationException ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to schedule task on Folia global region", ex);
            }
            return;
        }
        Bukkit.getScheduler().runTask(plugin, task);
    }

    private static boolean detectFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException ex) {
            return false;
        }
    }
}

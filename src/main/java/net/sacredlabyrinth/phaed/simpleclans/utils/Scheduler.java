package net.sacredlabyrinth.phaed.simpleclans.utils;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.TimeUnit;

/**
 * Thin wrapper over the Paper/Folia regionised schedulers.
 * <p>
 * The {@link org.bukkit.scheduler.BukkitScheduler} throws {@link UnsupportedOperationException} on Folia, so every
 * task in the plugin goes through here. On Paper (non-Folia) the global region scheduler runs on the main thread,
 * so behaviour there is unchanged.
 * <ul>
 *     <li>global: plugin-wide state, economy, custom events, broadcasts</li>
 *     <li>entity: anything that touches a player (inventories, commands, teleports, drops)</li>
 *     <li>region: anything that reads or writes blocks at a location</li>
 *     <li>async: database, network, I/O</li>
 * </ul>
 */
public final class Scheduler {

    private static final long MILLIS_PER_TICK = 50L;

    private Scheduler() {
    }

    /**
     * Runs the task on the global region thread on the next tick.
     */
    @NotNull
    public static ScheduledTask runGlobal(@NotNull Plugin plugin, @NotNull Runnable task) {
        return Bukkit.getGlobalRegionScheduler().run(plugin, t -> task.run());
    }

    /**
     * Runs the task on the global region thread after the delay (in ticks).
     */
    @NotNull
    public static ScheduledTask runGlobalLater(@NotNull Plugin plugin, @NotNull Runnable task, long delayTicks) {
        if (delayTicks < 1) {
            return runGlobal(plugin, task);
        }
        return Bukkit.getGlobalRegionScheduler().runDelayed(plugin, t -> task.run(), delayTicks);
    }

    /**
     * Runs the task repeatedly on the global region thread. Delay and period are in ticks (minimum 1).
     */
    @NotNull
    public static ScheduledTask runGlobalTimer(@NotNull Plugin plugin, @NotNull Runnable task, long delayTicks,
                                               long periodTicks) {
        return Bukkit.getGlobalRegionScheduler().runAtFixedRate(plugin, t -> task.run(), Math.max(1, delayTicks),
                Math.max(1, periodTicks));
    }

    /**
     * Runs the task asynchronously, as soon as possible.
     */
    @NotNull
    public static ScheduledTask runAsync(@NotNull Plugin plugin, @NotNull Runnable task) {
        return Bukkit.getAsyncScheduler().runNow(plugin, t -> task.run());
    }

    /**
     * Runs the task asynchronously and repeatedly. Delay and period are in ticks (converted to milliseconds).
     */
    @NotNull
    public static ScheduledTask runAsyncTimer(@NotNull Plugin plugin, @NotNull Runnable task, long delayTicks,
                                              long periodTicks) {
        return Bukkit.getAsyncScheduler().runAtFixedRate(plugin, t -> task.run(),
                Math.max(0, delayTicks) * MILLIS_PER_TICK, Math.max(1, periodTicks) * MILLIS_PER_TICK,
                TimeUnit.MILLISECONDS);
    }

    /**
     * Runs the task on the thread that owns the entity, on the next tick.
     *
     * @return the task, or null if the entity was removed (the task will not run)
     */
    @Nullable
    public static ScheduledTask runForEntity(@NotNull Plugin plugin, @NotNull Entity entity, @NotNull Runnable task) {
        return entity.getScheduler().run(plugin, t -> task.run(), null);
    }

    /**
     * Runs the task on the thread that owns the entity after the delay (in ticks, minimum 1).
     *
     * @return the task, or null if the entity was removed (the task will not run)
     */
    @Nullable
    public static ScheduledTask runForEntityLater(@NotNull Plugin plugin, @NotNull Entity entity,
                                                  @NotNull Runnable task, long delayTicks) {
        return entity.getScheduler().runDelayed(plugin, t -> task.run(), null, Math.max(1, delayTicks));
    }

    /**
     * Runs the task right away if the current thread owns the entity, otherwise schedules it on the entity's thread.
     */
    public static void executeForEntity(@NotNull Plugin plugin, @NotNull Entity entity, @NotNull Runnable task) {
        if (Bukkit.isOwnedByCurrentRegion(entity)) {
            task.run();
        } else {
            runForEntity(plugin, entity, task);
        }
    }

    /**
     * Runs the task on the thread that owns the region of the location, on the next tick.
     */
    public static void runAtLocation(@NotNull Plugin plugin, @NotNull Location location, @NotNull Runnable task) {
        Bukkit.getRegionScheduler().execute(plugin, location, task);
    }

    /**
     * Cancels the global and async tasks owned by the plugin (entity and region tasks die with the plugin).
     */
    public static void cancelAll(@NotNull Plugin plugin) {
        Bukkit.getGlobalRegionScheduler().cancelTasks(plugin);
        Bukkit.getAsyncScheduler().cancelTasks(plugin);
    }
}

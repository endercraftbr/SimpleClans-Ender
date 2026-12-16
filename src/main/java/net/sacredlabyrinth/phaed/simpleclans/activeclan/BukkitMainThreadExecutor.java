package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.concurrent.Executor;

/**
 * Schedules work on the Bukkit main thread via {@link org.bukkit.scheduler.BukkitScheduler#runTask}.
 * Directory and store I/O must never use this executor.
 */
public final class BukkitMainThreadExecutor implements Executor {

    private final Plugin plugin;

    public BukkitMainThreadExecutor(@NotNull Plugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public void execute(@NotNull Runnable command) {
        Objects.requireNonNull(command, "command");
        Bukkit.getScheduler().runTask(plugin, command);
    }
}

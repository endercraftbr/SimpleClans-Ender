package net.sacredlabyrinth.phaed.simpleclans.tasks;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import org.bukkit.Bukkit;
import net.sacredlabyrinth.phaed.simpleclans.utils.Scheduler;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.ECONOMY_BANK_HISTORY_ENABLED;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.ECONOMY_BANK_HISTORY_RETENTION_DAYS;

public class BankHistoryCleanupTask implements Runnable {

    private final SimpleClans plugin;
    private final SettingsManager settingsManager;

    public BankHistoryCleanupTask() {
        this.plugin = SimpleClans.getInstance();
        this.settingsManager = plugin.getSettingsManager();
    }

    public void start() {
        Scheduler.runAsync(plugin, this);
        Scheduler.runAsyncTimer(plugin, this, 20L * 60L * 60L, 20L * 60L * 60L * 24L);
    }

    @Override
    public void run() {
        if (!settingsManager.is(ECONOMY_BANK_HISTORY_ENABLED)) {
            return;
        }
        int retentionDays = settingsManager.getInt(ECONOMY_BANK_HISTORY_RETENTION_DAYS);
        if (retentionDays <= 0) {
            return;
        }
        Instant cutoff = Instant.now().minus(retentionDays, ChronoUnit.DAYS);
        plugin.getStorageManager().deleteBankTransactionsOlderThan(cutoff);
    }
}

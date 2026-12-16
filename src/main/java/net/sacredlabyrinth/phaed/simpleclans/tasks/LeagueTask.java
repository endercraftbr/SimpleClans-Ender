package net.sacredlabyrinth.phaed.simpleclans.tasks;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueModule;
import net.sacredlabyrinth.phaed.simpleclans.managers.LeagueManager;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.concurrent.ExecutorService;

public class LeagueTask extends BukkitRunnable {

    private final SimpleClans plugin;
    private final LeagueModule leagueModule;

    public LeagueTask(LeagueModule leagueModule) {
        this.plugin = SimpleClans.getInstance();
        this.leagueModule = leagueModule;
    }

    public void start() {
        runTaskTimerAsynchronously(plugin, 20L * 60L, 20L * 60L);
    }

    @Override
    public void run() {
        ExecutorService executor = leagueModule.getExecutor();
        if (executor == null) {
            return;
        }
        executor.execute(new Runnable() {
            @Override
            public void run() {
                synchronized (leagueModule.getLifecycleLock()) {
                    LeagueManager manager = plugin.getLeagueManager();
                    if (manager == null || !manager.isEnabled()) {
                        return;
                    }
                    manager.ensureCurrentMonthlyPeriod();
                    manager.promoteScheduledSeasons();
                    manager.closeExpiredPeriods();
                }
            }
        });
    }
}

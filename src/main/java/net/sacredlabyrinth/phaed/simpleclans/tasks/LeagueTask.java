package net.sacredlabyrinth.phaed.simpleclans.tasks;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import org.bukkit.scheduler.BukkitRunnable;

public class LeagueTask extends BukkitRunnable {

    private final SimpleClans plugin = SimpleClans.getInstance();

    public void start() {
        runTaskTimer(plugin, 20L * 60L, 20L * 60L);
    }

    @Override
    public void run() {
        plugin.getLeagueManager().ensureCurrentMonthlyPeriod();
        plugin.getLeagueManager().promoteScheduledSeasons();
        plugin.getLeagueManager().closeExpiredPeriods();
    }
}

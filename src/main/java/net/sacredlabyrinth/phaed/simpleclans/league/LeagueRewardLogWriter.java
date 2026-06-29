package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.logging.Level;

public final class LeagueRewardLogWriter {

    private final SimpleClans plugin;

    public LeagueRewardLogWriter(SimpleClans plugin) {
        this.plugin = plugin;
    }

    public void write(LeaguePeriod period, LeagueRewardRun run) {
        File directory = new File(plugin.getDataFolder(), "league-rewards");
        if (!directory.exists() && !directory.mkdirs()) {
            plugin.getLogger().warning("Unable to create league reward log directory: " + directory);
            return;
        }

        File file = new File(directory, period.getSlug() + ".txt");
        try (FileWriter writer = new FileWriter(file, true)) {
            writer.write(line(period, run));
            writer.write(System.lineSeparator());
        } catch (IOException ex) {
            plugin.getLogger().log(Level.WARNING, "Unable to write league reward log", ex);
        }
    }

    private String line(LeaguePeriod period, LeagueRewardRun run) {
        return LocalDateTime.now()
                + " | " + run.getServerName()
                + " | " + period.getSlug()
                + " | " + run.getPosition()
                + " | " + run.getClanTag()
                + " | " + run.getTarget().name()
                + " | " + (run.getPlayerName() == null ? "" : run.getPlayerName())
                + " | " + run.getCommand()
                + " | " + run.getStatus().name()
                + " | " + (run.getError() == null ? "" : run.getError());
    }
}

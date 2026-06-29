package net.sacredlabyrinth.phaed.simpleclans.league;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;

public final class LeagueRewardParser {

    private final Logger logger;

    public LeagueRewardParser(Logger logger) {
        this.logger = logger;
    }

    public List<LeagueReward> parseMonthlyRewards(FileConfiguration config) {
        return parse(config.getConfigurationSection("league.monthly.rewards"));
    }

    public List<LeagueReward> parseSeasonRewards(FileConfiguration config) {
        return parse(config.getConfigurationSection("league.season.rewards"));
    }

    private List<LeagueReward> parse(ConfigurationSection section) {
        if (section == null) {
            return Collections.emptyList();
        }

        List<LeagueReward> rewards = new ArrayList<>();
        for (String key : section.getKeys(false)) {
            int position;
            try {
                position = Integer.parseInt(key);
            } catch (NumberFormatException ex) {
                warn("Skipping league reward with non-numeric position: " + key);
                continue;
            }

            ConfigurationSection rewardSection = section.getConfigurationSection(key);
            if (rewardSection == null) {
                continue;
            }

            LeagueRewardTarget target = parseTarget(rewardSection.getString("target", "clan"), key);
            if (target == null) {
                continue;
            }
            rewards.add(new LeagueReward(position, target,
                    rewardSection.getStringList("description"),
                    rewardSection.getStringList("commands")));
        }

        Collections.sort(rewards, new Comparator<LeagueReward>() {
            @Override
            public int compare(LeagueReward left, LeagueReward right) {
                return Integer.compare(left.getPosition(), right.getPosition());
            }
        });
        return rewards;
    }

    private LeagueRewardTarget parseTarget(String raw, String position) {
        try {
            return LeagueRewardTarget.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            warn("Skipping league reward " + position + " with invalid target: " + raw);
            return null;
        }
    }

    private void warn(String message) {
        if (logger != null) {
            logger.warning(message);
        }
    }
}

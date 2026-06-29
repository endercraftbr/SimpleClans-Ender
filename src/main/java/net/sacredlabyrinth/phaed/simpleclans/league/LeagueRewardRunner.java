package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import org.bukkit.Bukkit;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class LeagueRewardRunner {

    private final SimpleClans plugin;
    private final LeagueStorage storage;
    private final LeagueRewardLogWriter logWriter;

    public LeagueRewardRunner(SimpleClans plugin, LeagueStorage storage, LeagueRewardLogWriter logWriter) {
        this.plugin = plugin;
        this.storage = storage;
        this.logWriter = logWriter;
    }

    public List<LeagueRewardRun> run(LeaguePeriod period, List<LeagueStanding> standings, List<LeagueReward> rewards) {
        List<LeagueRewardRun> runs = new ArrayList<>();
        for (LeagueReward reward : rewards) {
            LeagueStanding standing = standingAt(standings, reward.getPosition());
            if (standing == null || reward.getCommands().isEmpty()) {
                continue;
            }
            Clan clan = plugin.getClanManager().getClan(standing.getClanTag());
            if (clan == null) {
                runs.add(record(period, reward, standing.getClanTag(), null, "",
                        LeagueRewardRunStatus.FAILED, null, "clan not found"));
                continue;
            }
            for (Recipient recipient : recipients(clan, reward.getTarget())) {
                for (String command : reward.getCommands()) {
                    String parsedCommand = replacePlaceholders(command, period, reward, standing, clan, recipient);
                    String successKey = successKey(period, reward.getPosition(), clan.getTag(),
                            reward.getTarget(), recipient.key, parsedCommand);
                    if (storage.successKeyExists(successKey)) {
                        continue;
                    }
                    runs.add(dispatch(period, reward, clan, recipient, parsedCommand, successKey));
                }
            }
        }
        return runs;
    }

    private LeagueRewardRun dispatch(LeaguePeriod period, LeagueReward reward, Clan clan,
                                     Recipient recipient, String command, String successKey) {
        try {
            Runnable dispatch = () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command);
            if (Bukkit.isPrimaryThread()) {
                dispatch.run();
            } else {
                Bukkit.getScheduler().runTask(plugin, dispatch);
            }
            return record(period, reward, clan.getTag(), recipient, command,
                    LeagueRewardRunStatus.SUCCESS, successKey, null);
        } catch (RuntimeException ex) {
            return record(period, reward, clan.getTag(), recipient, command,
                    LeagueRewardRunStatus.FAILED, null, ex.getMessage());
        }
    }

    private LeagueRewardRun record(LeaguePeriod period, LeagueReward reward, String clanTag,
                                   Recipient recipient, String command, LeagueRewardRunStatus status,
                                   String successKey, String error) {
        LeagueRewardRun run = new LeagueRewardRun(0L, period.getId(), reward.getPosition(), clanTag,
                reward.getTarget(), recipient == null ? "clan:" + clanTag : recipient.key,
                recipient == null ? null : recipient.uuid, recipient == null ? null : recipient.name,
                command, status, successKey, error, getServerName(), LocalDateTime.now());
        LeagueRewardRun inserted = storage.insertRewardRun(run);
        logWriter.write(period, inserted);
        if (plugin.getProxyManager() != null) {
            plugin.getProxyManager().sendLeagueRewardRunUpdate(period.getSlug());
        }
        return inserted;
    }

    private List<Recipient> recipients(Clan clan, LeagueRewardTarget target) {
        List<Recipient> recipients = new ArrayList<>();
        if (target == LeagueRewardTarget.CLAN) {
            recipients.add(new Recipient("clan:" + clan.getTag(), null, null));
            return recipients;
        }

        List<ClanPlayer> players = target == LeagueRewardTarget.LEADERS ? clan.getLeaders() : clan.getMembers();
        for (ClanPlayer player : players) {
            recipients.add(new Recipient("player:" + player.getUniqueId(), player.getUniqueId(), player.getName()));
        }
        return recipients;
    }

    private String replacePlaceholders(String command, LeaguePeriod period, LeagueReward reward,
                                       LeagueStanding standing, Clan clan, Recipient recipient) {
        String playerName = recipient.name == null ? "" : recipient.name;
        UUID playerUuid = recipient.uuid;
        return command
                .replace("%period_slug%", period.getSlug())
                .replace("%period_name%", period.getDisplayName())
                .replace("%period_type%", period.getType().name())
                .replace("%position%", String.valueOf(reward.getPosition()))
                .replace("%points%", String.valueOf(standing.getPoints()))
                .replace("%clan_tag%", clan.getTag())
                .replace("%clan_name%", clan.getName())
                .replace("%player%", playerName)
                .replace("%player_uuid%", playerUuid == null ? "" : playerUuid.toString());
    }

    private String successKey(LeaguePeriod period, int position, String clanTag,
                              LeagueRewardTarget target, String recipientKey, String command) {
        return period.getSlug() + "|" + position + "|" + clanTag + "|" + target.name()
                + "|" + recipientKey + "|" + command;
    }

    private LeagueStanding standingAt(List<LeagueStanding> standings, int position) {
        for (LeagueStanding standing : standings) {
            if (standing.getPosition() == position) {
                return standing;
            }
        }
        return null;
    }

    private String getServerName() {
        return plugin.getSyncSettingsManager().getServerId();
    }

    private static final class Recipient {
        private final String key;
        private final UUID uuid;
        private final String name;

        private Recipient(String key, UUID uuid, String name) {
            this.key = key;
            this.uuid = uuid;
            this.name = name;
        }
    }
}

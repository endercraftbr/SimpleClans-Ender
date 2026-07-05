package net.sacredlabyrinth.phaed.simpleclans.commands.staff;

import co.aikar.commands.BaseCommand;
import co.aikar.commands.annotation.CommandAlias;
import co.aikar.commands.annotation.CommandCompletion;
import co.aikar.commands.annotation.CommandPermission;
import co.aikar.commands.annotation.Conditions;
import co.aikar.commands.annotation.Dependency;
import co.aikar.commands.annotation.Description;
import co.aikar.commands.annotation.Name;
import co.aikar.commands.annotation.Optional;
import co.aikar.commands.annotation.Single;
import co.aikar.commands.annotation.Subcommand;
import net.sacredlabyrinth.phaed.simpleclans.ChatBlock;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.commands.ClanInput;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueDateFormat;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueException;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriod;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePointEntry;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueRewardRun;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueRewardRunStatus;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueScope;
import net.sacredlabyrinth.phaed.simpleclans.managers.LeagueManager;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

@CommandAlias("%clan")
@Conditions("%basic_conditions")
public class LeagueAdminCommands extends BaseCommand {

    @Dependency
    private LeagueManager leagueManager;
    @Dependency
    private SimpleClans plugin;

    @Subcommand("%admin %liga %season %create")
    @CommandPermission("simpleclans.admin.league")
    @Description("{@@command.description.league.admin.season.create}")
    public void createSeason(CommandSender sender, @Name("slug") String slug,
                             @Name("start") String start, @Name("end") String end,
                             @Single @Name("displayName") String displayName) {
        try {
            LeaguePeriod period = leagueManager.createSeason(slug, parseDate(start), parseDate(end),
                    displayName, sender.getName());
            ChatBlock.sendMessage(sender, ChatColor.AQUA + lang("league.season.created", sender, period.getSlug()));
        } catch (DateTimeParseException ex) {
            ChatBlock.sendMessageKey(sender, "league.date.invalid");
        } catch (LeagueException ex) {
            ChatBlock.sendMessageKey(sender, ex.getMessageKey());
        }
    }

    @Subcommand("%admin %liga %season %close")
    @CommandPermission("simpleclans.admin.league")
    @CommandCompletion("@leagueperiods")
    @Description("{@@command.description.league.admin.season.close}")
    public void closeSeason(CommandSender sender, @Name("slug") String slug) {
        try {
            leagueManager.closeSeason(slug, sender.getName());
            ChatBlock.sendMessage(sender, ChatColor.AQUA + lang("league.season.closed", sender, slug));
        } catch (LeagueException ex) {
            ChatBlock.sendMessageKey(sender, ex.getMessageKey());
        }
    }

    @Subcommand("%admin %liga %addpoints")
    @CommandPermission("simpleclans.admin.league")
    @CommandCompletion("@clans")
    @Description("{@@command.description.league.admin.addpoints}")
    public void addPoints(CommandSender sender, @Name("clan") ClanInput clanInput,
                          @Name("points") int points, @Name("scope") LeagueScope scope,
                          @Single @Name("reason") String reason) {
        changePoints(sender, clanInput, points, scope, reason, true);
    }

    @Subcommand("%admin %liga %removepoints")
    @CommandPermission("simpleclans.admin.league")
    @CommandCompletion("@clans")
    @Description("{@@command.description.league.admin.removepoints}")
    public void removePoints(CommandSender sender, @Name("clan") ClanInput clanInput,
                             @Name("points") int points, @Name("scope") LeagueScope scope,
                             @Single @Name("reason") String reason) {
        changePoints(sender, clanInput, points, scope, reason, false);
    }

    @Subcommand("%admin %liga %entries")
    @CommandPermission("simpleclans.admin.league")
    @CommandCompletion("@clans @leagueperiods")
    @Description("{@@command.description.league.admin.entries}")
    public void entries(CommandSender sender, @Optional @Name("clan") ClanInput clanInput,
                        @Optional @Name("period") String periodSlug) {
        List<LeaguePointEntry> entries = leagueManager.getAuditEntries(
                clanInput == null ? null : clanInput.getClan().getTag(), periodSlug);
        if (entries.isEmpty()) {
            ChatBlock.sendMessage(sender, ChatColor.YELLOW + lang("league.no.entries", sender));
            return;
        }
        int limit = Math.min(10, entries.size());
        for (int i = 0; i < limit; i++) {
            LeaguePointEntry entry = entries.get(i);
            ChatBlock.sendMessage(sender, ChatColor.YELLOW + lang("league.admin.entry.line", sender,
                    entry.getClanTag(), entry.getPointsDelta(), entry.getReason(), entry.getCreatedBy()));
        }
    }

    @Subcommand("%admin %liga %reload")
    @CommandPermission("simpleclans.admin.league")
    @Description("{@@command.description.league.admin.reload}")
    public void reload(CommandSender sender) {
        plugin.getSyncSettingsManager().reload();
        leagueManager.reload();
        ChatBlock.sendMessage(sender, ChatColor.AQUA + lang("league.admin.reload",
                sender, plugin.getProxyManager().getStatus()));
    }

    @Subcommand("%admin %liga %rewards %run")
    @CommandPermission("simpleclans.admin.league")
    @CommandCompletion("@leagueperiods")
    @Description("{@@command.description.league.admin.rewards.run}")
    public void runRewards(CommandSender sender, @Name("period") String periodSlug) {
        try {
            LeaguePeriod period = leagueManager.resolvePeriod(periodSlug);
            List<LeagueRewardRun> runs = leagueManager.runRewards(period);
            long failures = runs.stream().filter(run -> run.getStatus() == LeagueRewardRunStatus.FAILED).count();
            ChatBlock.sendMessage(sender, ChatColor.AQUA + lang("league.rewards.executed", sender,
                    runs.size(), failures));
        } catch (LeagueException ex) {
            ChatBlock.sendMessageKey(sender, ex.getMessageKey());
        }
    }

    @Subcommand("%admin %liga %rewards %status")
    @CommandPermission("simpleclans.admin.league")
    @CommandCompletion("@leagueperiods")
    @Description("{@@command.description.league.admin.rewards.status}")
    public void rewardStatus(CommandSender sender, @Name("period") String periodSlug) {
        try {
            LeaguePeriod period = leagueManager.resolvePeriod(periodSlug);
            List<LeagueRewardRun> runs = leagueManager.getRewardRuns(period);
            long failures = runs.stream().filter(run -> run.getStatus() == LeagueRewardRunStatus.FAILED).count();
            long successes = runs.size() - failures;
            ChatBlock.sendMessage(sender, ChatColor.AQUA + lang("league.rewards.status", sender,
                    period.getSlug(), successes, failures, plugin.getProxyManager().getStatus()));
        } catch (LeagueException ex) {
            ChatBlock.sendMessageKey(sender, ex.getMessageKey());
        }
    }

    private void changePoints(CommandSender sender, ClanInput clanInput, int points,
                              LeagueScope scope, String reason, boolean add) {
        try {
            if (points <= 0) {
                throw new LeagueException("league.points.invalid");
            }
            List<LeaguePointEntry> entries = add
                    ? leagueManager.addPoints(clanInput.getClan(), points, scope, reason, sender.getName())
                    : leagueManager.removePoints(clanInput.getClan(), points, scope, reason, sender.getName());
            ChatBlock.sendMessage(sender, ChatColor.AQUA + lang("league.points.changed", sender,
                    entries.size(), clanInput.getClan().getTag()));
        } catch (LeagueException ex) {
            ChatBlock.sendMessageKey(sender, ex.getMessageKey());
        }
    }

    private LocalDateTime parseDate(String value) {
        return LeagueDateFormat.parse(value);
    }
}

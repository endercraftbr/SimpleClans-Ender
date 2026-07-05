package net.sacredlabyrinth.phaed.simpleclans.commands.general;

import co.aikar.commands.BaseCommand;
import co.aikar.commands.annotation.CommandAlias;
import co.aikar.commands.annotation.CommandCompletion;
import co.aikar.commands.annotation.CommandPermission;
import co.aikar.commands.annotation.Conditions;
import co.aikar.commands.annotation.Dependency;
import co.aikar.commands.annotation.Description;
import co.aikar.commands.annotation.Name;
import co.aikar.commands.annotation.Optional;
import co.aikar.commands.annotation.Subcommand;
import net.sacredlabyrinth.phaed.simpleclans.ChatBlock;
import net.sacredlabyrinth.phaed.simpleclans.commands.ClanInput;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueException;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriod;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodType;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePointBalance;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePointEntry;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueStanding;
import net.sacredlabyrinth.phaed.simpleclans.managers.LeagueManager;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;

import java.util.List;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

@CommandAlias("%clan")
@Conditions("%basic_conditions")
public class LeagueCommands extends BaseCommand {

    @Dependency
    private LeagueManager leagueManager;

    @Subcommand("%liga")
    @CommandPermission("simpleclans.anyone.league")
    @Description("{@@command.description.league}")
    public void summary(CommandSender sender) {
        ChatBlock.sendMessage(sender, ChatColor.GOLD + lang("league.summary.header", sender));
        ChatBlock.sendMessage(sender, ChatColor.YELLOW + lang("league.summary.monthly", sender));
        ChatBlock.sendMessage(sender, ChatColor.YELLOW + lang("league.summary.season", sender));
        ChatBlock.sendMessage(sender, ChatColor.YELLOW + lang("league.summary.history", sender));
    }

    @Subcommand("%liga %ranking %mensal")
    @CommandPermission("simpleclans.anyone.league")
    @CommandCompletion("@leagueperiods")
    @Description("{@@command.description.league.monthly}")
    public void monthlyRanking(CommandSender sender, @Optional @Name("period") String periodSlug) {
        sendRanking(sender, LeaguePeriodType.MONTHLY, periodSlug);
    }

    @Subcommand("%liga %ranking %temporada")
    @CommandPermission("simpleclans.anyone.league")
    @CommandCompletion("@leagueperiods")
    @Description("{@@command.description.league.season}")
    public void seasonRanking(CommandSender sender, @Optional @Name("period") String periodSlug) {
        sendRanking(sender, LeaguePeriodType.SEASON, periodSlug);
    }

    @Subcommand("%liga %historico")
    @CommandPermission("simpleclans.anyone.league")
    @CommandCompletion("@clans @leagueperiods")
    @Description("{@@command.description.league.history}")
    public void history(CommandSender sender, @Name("clan") ClanInput clanInput,
                        @Optional @Name("period") String periodSlug) {
        try {
            LeaguePeriod period = periodSlug == null || periodSlug.trim().isEmpty()
                    ? leagueManager.resolvePeriod(LeaguePeriodType.MONTHLY, null)
                    : leagueManager.resolvePeriod(periodSlug);
            List<LeaguePointEntry> entries = leagueManager.getPublicHistory(period, clanInput.getClan().getTag());
            ChatBlock.sendMessage(sender, ChatColor.GOLD + lang("league.history.header", sender,
                    clanInput.getClan().getTag(), period.getDisplayName()));
            if (entries.isEmpty()) {
                ChatBlock.sendMessage(sender, ChatColor.YELLOW + lang("league.no.entries", sender));
                return;
            }
            List<LeaguePointBalance.Snapshot> balances = LeaguePointBalance.computeRunningBalances(entries);
            for (int i = 0; i < entries.size(); i++) {
                LeaguePointEntry entry = entries.get(i);
                LeaguePointBalance.Snapshot balance = balances.get(i);
                int delta = entry.getPointsDelta();
                String deltaSigned = (delta >= 0 ? "+" : "") + delta;
                ChatBlock.sendMessage(sender, ChatColor.YELLOW + lang("league.history.line", sender,
                        deltaSigned, balance.getBalanceBefore(), balance.getBalanceAfter(),
                        entry.getReason(), entry.getCreatedBy()));
            }
        } catch (LeagueException ex) {
            ChatBlock.sendMessageKey(sender, ex.getMessageKey());
        }
    }

    private void sendRanking(CommandSender sender, LeaguePeriodType type, String periodSlug) {
        try {
            LeaguePeriod period = leagueManager.resolvePeriod(type, periodSlug);
            List<LeagueStanding> standings = leagueManager.getStandings(period);
            ChatBlock.sendMessage(sender, ChatColor.GOLD + lang("league.ranking.header", sender,
                    period.getDisplayName()));
            if (standings.isEmpty()) {
                ChatBlock.sendMessage(sender, ChatColor.YELLOW + lang("league.ranking.empty", sender));
                return;
            }
            int limit = Math.min(10, standings.size());
            for (int i = 0; i < limit; i++) {
                LeagueStanding standing = standings.get(i);
                ChatBlock.sendMessage(sender, ChatColor.YELLOW + lang("league.ranking.line", sender,
                        standing.getPosition(), standing.getClanTag(), standing.getPoints()));
            }
        } catch (LeagueException ex) {
            ChatBlock.sendMessageKey(sender, ex.getMessageKey());
        }
    }
}

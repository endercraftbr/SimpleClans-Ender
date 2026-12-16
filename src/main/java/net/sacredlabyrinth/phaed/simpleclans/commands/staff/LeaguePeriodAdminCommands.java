package net.sacredlabyrinth.phaed.simpleclans.commands.staff;

import co.aikar.commands.BaseCommand;
import co.aikar.commands.annotation.CommandAlias;
import co.aikar.commands.annotation.CommandCompletion;
import co.aikar.commands.annotation.CommandPermission;
import co.aikar.commands.annotation.Dependency;
import co.aikar.commands.annotation.Description;
import co.aikar.commands.annotation.Name;
import co.aikar.commands.annotation.Optional;
import co.aikar.commands.annotation.Single;
import co.aikar.commands.annotation.Subcommand;
import net.sacredlabyrinth.phaed.simpleclans.ChatBlock;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueDateFormat;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueException;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriod;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePointEntry;
import net.sacredlabyrinth.phaed.simpleclans.managers.LeagueManager;
import org.bukkit.command.CommandSender;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

@CommandAlias("%clan")
public class LeaguePeriodAdminCommands extends BaseCommand {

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
            ChatBlock.sendMessage(sender, lang("league.season.created", sender, period.getSlug()));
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
            ChatBlock.sendMessage(sender, lang("league.season.closed", sender, slug));
        } catch (LeagueException ex) {
            ChatBlock.sendMessageKey(sender, ex.getMessageKey());
        }
    }

    @Subcommand("%admin %liga %entries")
    @CommandPermission("simpleclans.admin.league")
    @CommandCompletion("@leaguegroups @leagueperiods")
    @Description("{@@command.description.league.admin.entries}")
    public void entries(CommandSender sender,
                        @Optional @Name("group") String groupId,
                        @Optional @Name("clanId") Long clanId,
                        @Optional @Name("period") String periodSlug) {
        List<LeaguePointEntry> entries = leagueManager.getAuditEntries(
                groupId == null ? null : groupId,
                clanId == null ? 0L : clanId,
                periodSlug);
        if (entries.isEmpty()) {
            ChatBlock.sendMessage(sender, lang("league.no.entries", sender));
            return;
        }
        int limit = Math.min(10, entries.size());
        for (int i = 0; i < limit; i++) {
            LeaguePointEntry entry = entries.get(i);
            ChatBlock.sendMessage(sender, lang("league.admin.entry.line", sender,
                    entry.getClanTag(), entry.getPointsDelta(), entry.getReason(), entry.getCreatedBy()));
        }
    }

    @Subcommand("%admin %liga %reload")
    @CommandPermission("simpleclans.admin.league")
    @Description("{@@command.description.league.admin.reload}")
    public void reload(CommandSender sender) {
        plugin.getSyncSettingsManager().reload();
        leagueManager.reload();
        ChatBlock.sendMessage(sender, lang("league.admin.reload",
                sender, plugin.getProxyManager().getStatus()));
    }

    private LocalDateTime parseDate(String value) {
        return LeagueDateFormat.parse(value);
    }
}

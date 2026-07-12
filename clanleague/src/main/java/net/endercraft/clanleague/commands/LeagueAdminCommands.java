package net.endercraft.clanleague.commands;

import co.aikar.commands.BaseCommand;
import co.aikar.commands.annotation.CommandAlias;
import co.aikar.commands.annotation.CommandCompletion;
import co.aikar.commands.annotation.CommandPermission;
import co.aikar.commands.annotation.Dependency;
import co.aikar.commands.annotation.Description;
import co.aikar.commands.annotation.Name;
import co.aikar.commands.annotation.Single;
import co.aikar.commands.annotation.Subcommand;
import net.endercraft.clanleague.ClanLeaguePlugin;
import net.endercraft.clanleague.LeagueRole;
import net.endercraft.clanleague.domain.LeagueException;
import net.endercraft.clanleague.service.LeagueManager;
import net.endercraft.clanleague.util.LeagueMessages;
import org.bukkit.command.CommandSender;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

@CommandAlias("clanleague|clleague")
public class LeagueAdminCommands extends BaseCommand {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    @Dependency
    private ClanLeaguePlugin plugin;

    @Subcommand("season create")
    @CommandPermission("clanleague.admin.season")
    @Description("{@@clanleague.command.season.create}")
    public void createSeason(CommandSender sender, @Name("slug") String slug,
                             @Name("start") String start, @Name("end") String end,
                             @Single @Name("displayName") String displayName) {
        if (plugin.getRole() != LeagueRole.CORE) {
            sendKey(sender, "clanleague.role.forbidden");
            return;
        }
        LeagueManager manager = plugin.getManager();
        if (manager == null) {
            sendKey(sender, "clanleague.unavailable");
            return;
        }
        try {
            manager.createSeason(slug, parseDate(start), parseDate(end), displayName, sender.getName());
            sender.sendMessage(msg("clanleague.season.created", slug));
        } catch (DateTimeParseException ex) {
            sendKey(sender, "clanleague.date.invalid");
        } catch (LeagueException ex) {
            sendKey(sender, ex.getMessageKey());
        }
    }

    @Subcommand("season close")
    @CommandPermission("clanleague.admin.season")
    @Description("{@@clanleague.command.season.close}")
    public void closeSeason(CommandSender sender, @Name("slug") String slug) {
        if (plugin.getRole() != LeagueRole.CORE) {
            sendKey(sender, "clanleague.role.forbidden");
            return;
        }
        LeagueManager manager = plugin.getManager();
        if (manager == null) {
            sendKey(sender, "clanleague.unavailable");
            return;
        }
        try {
            manager.closePeriod(slug, sender.getName());
            sender.sendMessage(msg("clanleague.season.closed", slug));
        } catch (LeagueException ex) {
            sendKey(sender, ex.getMessageKey());
        }
    }

    private LocalDateTime parseDate(String value) {
        return LocalDateTime.parse(value, DATE_TIME);
    }

    private void sendKey(CommandSender sender, String key) {
        sender.sendMessage(LeagueMessages.get(plugin, key));
    }

    private String msg(String key, Object... args) {
        return LeagueMessages.format(plugin, key, args);
    }
}

package net.sacredlabyrinth.phaed.simpleclans.commands.clan;

import co.aikar.commands.BaseCommand;
import co.aikar.commands.annotation.CommandAlias;
import co.aikar.commands.annotation.CommandCompletion;
import co.aikar.commands.annotation.CommandPermission;
import co.aikar.commands.annotation.Description;
import co.aikar.commands.annotation.Subcommand;
import co.aikar.commands.annotation.Syntax;
import net.endercraft.clanleague.api.LeagueClanRef;
import net.endercraft.clanleague.api.LeaguePointsRequest;
import net.endercraft.clanleague.api.LeaguePointsResult;
import net.endercraft.clanleague.api.LeaguePointsStatus;
import net.endercraft.clanleague.api.LeagueScope;
import net.sacredlabyrinth.phaed.simpleclans.ChatBlock;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.commands.ClanInput;
import net.sacredlabyrinth.phaed.simpleclans.league.ClanLeagueHook;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static org.bukkit.ChatColor.RED;

@CommandAlias("%clan")
@Subcommand("league")
public class LeagueCommands extends BaseCommand {

    @co.aikar.commands.annotation.Dependency
    private SimpleClans plugin;
    @co.aikar.commands.annotation.Dependency
    private ClanManager clanManager;

    @Subcommand("addpoints")
    @CommandPermission("simpleclans.admin.league")
    @CommandCompletion("@clans MONTHLY|SEASON|BOTH")
    @Syntax("<tag> <points> <scope> <reason...>")
    @Description("Submit league points for a clan via ClanLeague API")
    public void addPoints(CommandSender sender, @co.aikar.commands.annotation.Name("tag") ClanInput clanInput,
                          int points, String scopeRaw, String[] reasonParts) {
        ClanLeagueHook hook = plugin.getClanLeagueHook();
        if (hook == null || !hook.isAvailable()) {
            ChatBlock.sendMessage(sender, RED + lang("league.disabled", sender instanceof Player ? (Player) sender : null));
            return;
        }
        if (points == 0) {
            ChatBlock.sendMessage(sender, RED + lang("league.points.invalid", sender instanceof Player ? (Player) sender : null));
            return;
        }
        Clan clan = clanInput.getClan();
        if (clan.getDatabaseId() <= 0) {
            ChatBlock.sendMessage(sender, RED + lang("league.clan.identity.missing", sender instanceof Player ? (Player) sender : null));
            return;
        }
        LeagueScope scope;
        try {
            scope = LeagueScope.valueOf(scopeRaw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            ChatBlock.sendMessage(sender, RED + lang("league.points.invalid", sender instanceof Player ? (Player) sender : null));
            return;
        }
        String reason = joinReason(reasonParts);
        String createdBy = sender.getName();
        String operationKey = "sc:" + UUID.randomUUID();
        LeagueClanRef clanRef = new LeagueClanRef(hook.localGroupId(), clan.getDatabaseId(),
                clan.getTag(), clan.getName());
        LeaguePointsRequest request = new LeaguePointsRequest(clanRef, points, scope, reason, createdBy, operationKey);
        CompletionStage<LeaguePointsResult> stage = hook.points().submit(request);
        stage.whenComplete((result, error) -> plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (error != null || result == null) {
                ChatBlock.sendMessage(sender, RED + lang("league.points.transient", sender instanceof Player ? (Player) sender : null));
                return;
            }
            if (result.getStatus() == LeaguePointsStatus.APPLIED
                    || result.getStatus() == LeaguePointsStatus.ALREADY_APPLIED) {
                ChatBlock.sendMessage(sender, lang("league.points.applied", sender instanceof Player ? (Player) sender : null,
                        clan.getTag(), points, scope.name()));
                return;
            }
            String key = result.getMessageKey() == null ? "league.points.rejected" : result.getMessageKey();
            ChatBlock.sendMessage(sender, RED + lang(key, sender instanceof Player ? (Player) sender : null));
        }));
    }

    private static String joinReason(String[] reasonParts) {
        if (reasonParts == null || reasonParts.length == 0) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < reasonParts.length; i++) {
            if (i > 0) {
                builder.append(' ');
            }
            builder.append(reasonParts[i]);
        }
        return builder.toString().trim();
    }
}

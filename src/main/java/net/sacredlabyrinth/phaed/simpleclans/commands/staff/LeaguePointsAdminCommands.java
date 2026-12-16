package net.sacredlabyrinth.phaed.simpleclans.commands.staff;

import co.aikar.commands.BaseCommand;
import co.aikar.commands.annotation.CommandAlias;
import co.aikar.commands.annotation.CommandCompletion;
import co.aikar.commands.annotation.CommandPermission;
import co.aikar.commands.annotation.Conditions;
import co.aikar.commands.annotation.Dependency;
import co.aikar.commands.annotation.Description;
import co.aikar.commands.annotation.Name;
import co.aikar.commands.annotation.Single;
import co.aikar.commands.annotation.Subcommand;
import net.sacredlabyrinth.phaed.simpleclans.ChatBlock;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.commands.ClanInput;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueException;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueScope;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsRequest;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsResult;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsService;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsStatus;
import net.sacredlabyrinth.phaed.simpleclans.managers.SyncSettingsManager;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;

import java.util.UUID;
import java.util.logging.Level;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

@CommandAlias("%clan")
@Conditions("%basic_conditions")
public class LeaguePointsAdminCommands extends BaseCommand {

    @Dependency
    private SimpleClans plugin;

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

    private void changePoints(CommandSender sender, ClanInput clanInput, int points,
                              LeagueScope scope, String reason, boolean add) {
        LeaguePointsService pointsService = plugin.getLeaguePointsService();
        if (pointsService == null) {
            ChatBlock.sendMessageKey(sender, "league.disabled");
            return;
        }
        try {
            if (points <= 0) {
                throw new LeagueException("league.points.invalid");
            }
            Clan clan = clanInput.getClan();
            if (clan.getDatabaseId() <= 0) {
                throw new LeagueException("league.clan.identity.missing");
            }
            int signedPoints = add ? points : -points;
            LeaguePointsRequest request = request(clan, signedPoints, scope, reason, sender);
            pointsService.submit(request).whenComplete(new java.util.function.BiConsumer<LeaguePointsResult, Throwable>() {
                @Override
                public void accept(LeaguePointsResult result, Throwable error) {
                    Bukkit.getScheduler().runTask(plugin, new Runnable() {
                        @Override
                        public void run() {
                            reply(sender, clan, result, error);
                        }
                    });
                }
            });
        } catch (LeagueException ex) {
            ChatBlock.sendMessageKey(sender, ex.getMessageKey());
        }
    }

    LeaguePointsRequest request(Clan clan, int signedPoints, LeagueScope scope,
                                        String reason, CommandSender sender) {
        SyncSettingsManager syncSettings = plugin.getSyncSettingsManager();
        LeagueClanRef ref = new LeagueClanRef(
                syncSettings.getGroupId(),
                clan.getDatabaseId(),
                clan.getTag(),
                clan.getName());
        return new LeaguePointsRequest(ref, signedPoints, scope, reason, sender.getName(),
                "command:" + syncSettings.getServerId() + ":" + UUID.randomUUID());
    }

    String messageKeyForResult(LeaguePointsResult result) {
        if (result == null) {
            return "league.points.transient";
        }
        switch (result.getStatus()) {
            case APPLIED:
                return "league.points.applied";
            case ALREADY_APPLIED:
                return "league.points.already_applied";
            case CONFLICT:
                return "league.points.conflict";
            case REJECTED:
                return result.getMessageKey() == null ? "league.points.rejected" : result.getMessageKey();
            case TRANSIENT_FAILURE:
                return result.getMessageKey() == null ? "league.points.transient" : result.getMessageKey();
            default:
                return "league.points.rejected";
        }
    }

    private void reply(CommandSender sender, Clan clan, LeaguePointsResult result, Throwable error) {
        if (error != null) {
            plugin.getLogger().log(Level.SEVERE, "League points command failed", error);
            ChatBlock.sendMessageKey(sender, "league.points.transient");
            return;
        }
        if (result == null) {
            ChatBlock.sendMessageKey(sender, "league.points.transient");
            return;
        }
        if (result.getStatus() == LeaguePointsStatus.APPLIED) {
            ChatBlock.sendMessage(sender, lang("league.points.applied", sender,
                    result.getEntries().size(), clan.getTag()));
            return;
        }
        ChatBlock.sendMessageKey(sender, messageKeyForResult(result));
    }
}

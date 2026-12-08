package net.endercraft.clanleague.commands;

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
import net.endercraft.clanleague.ClanLeaguePlugin;
import net.endercraft.clanleague.LeagueRole;
import net.endercraft.clanleague.api.LeagueClanRef;
import net.endercraft.clanleague.api.LeaguePointsRequest;
import net.endercraft.clanleague.api.LeaguePointsResult;
import net.endercraft.clanleague.api.LeaguePointsService;
import net.endercraft.clanleague.api.LeaguePointsStatus;
import net.endercraft.clanleague.api.LeagueScope;
import net.endercraft.clanleague.util.LeagueAppliedPeriods;
import net.endercraft.clanleague.util.LeagueMessages;
import net.endercraft.clanleague.util.LeagueScheduler;
import org.bukkit.command.CommandSender;

import java.util.UUID;
import java.util.logging.Level;

@CommandAlias("clanleague|clleague")
public class LeaguePointsCommands extends BaseCommand {

    @Dependency
    private ClanLeaguePlugin plugin;

    @Subcommand("addpoints")
    @CommandPermission("clanleague.admin.points")
    @CommandCompletion("@leaguescopes")
    @Description("{@@clanleague.command.addpoints}")
    public void addPoints(CommandSender sender,
                          @Optional @Name("groupId") String groupId,
                          @Name("clanId") long clanId,
                          @Name("tag") String tag,
                          @Name("name") String name,
                          @Name("points") int points,
                          @Name("scope") LeagueScope scope,
                          @Single @Name("reason") String reason) {
        changePoints(sender, groupId, clanId, tag, name, points, scope, reason);
    }

    @Subcommand("removepoints")
    @CommandPermission("clanleague.admin.points")
    @CommandCompletion("@leaguescopes")
    @Description("{@@clanleague.command.removepoints}")
    public void removePoints(CommandSender sender,
                             @Optional @Name("groupId") String groupId,
                             @Name("clanId") long clanId,
                             @Name("tag") String tag,
                             @Name("name") String name,
                             @Name("points") int points,
                             @Name("scope") LeagueScope scope,
                             @Single @Name("reason") String reason) {
        changePoints(sender, groupId, clanId, tag, name, -points, scope, reason);
    }

    private void changePoints(CommandSender sender, String groupId, long clanId, String tag, String name,
                              int signedPoints, LeagueScope scope, String reason) {
        LeaguePointsService pointsService = plugin.getPointsService();
        if (pointsService == null || !plugin.isAvailable()) {
            sender.sendMessage(LeagueMessages.get(plugin, "clanleague.unavailable"));
            return;
        }
        if (signedPoints == 0) {
            sender.sendMessage(LeagueMessages.get(plugin, "clanleague.points.invalid"));
            return;
        }
        String resolvedGroupId = resolveGroupId(groupId);
        if (resolvedGroupId == null) {
            sender.sendMessage(LeagueMessages.get(plugin, "clanleague.group.forbidden"));
            return;
        }
        LeaguePointsRequest request = new LeaguePointsRequest(
                new LeagueClanRef(resolvedGroupId, clanId, tag, name),
                signedPoints, scope, reason, sender.getName(),
                "command:" + plugin.getConfig().getString("server-id", "server") + ":" + UUID.randomUUID());
        pointsService.submit(request).whenComplete(new java.util.function.BiConsumer<LeaguePointsResult, Throwable>() {
            @Override
            public void accept(LeaguePointsResult result, Throwable error) {
                LeagueScheduler.runSync(plugin, new Runnable() {
                    @Override
                    public void run() {
                        reply(sender, tag, signedPoints, scope, result, error);
                    }
                });
            }
        });
    }

    private String resolveGroupId(String groupId) {
        if (plugin.getRole() == LeagueRole.NODE) {
            String configured = plugin.getConfig().getString("group-id", "");
            if (groupId != null && !groupId.isEmpty() && !configured.equals(groupId)) {
                return null;
            }
            return configured;
        }
        return groupId;
    }

    private void reply(CommandSender sender, String tag, int signedPoints, LeagueScope scope,
                       LeaguePointsResult result, Throwable error) {
        if (error != null) {
            plugin.getLogger().log(Level.SEVERE, "League points command failed", error);
            sender.sendMessage(LeagueMessages.get(plugin, "clanleague.points.transient"));
            return;
        }
        if (result == null) {
            sender.sendMessage(LeagueMessages.get(plugin, "clanleague.points.transient"));
            return;
        }
        if (result.getStatus() == LeaguePointsStatus.APPLIED
                || result.getStatus() == LeaguePointsStatus.ALREADY_APPLIED) {
            if (result.getEntries().isEmpty()) {
                sender.sendMessage(LeagueMessages.get(plugin, "clanleague.points.no.periods"));
                return;
            }
            int displayPoints = Math.abs(signedPoints);
            if (LeagueAppliedPeriods.isPartialBoth(scope, result.getEntries().size())) {
                String periodLabels = LeagueAppliedPeriods.formatLabels(result.getEntries(),
                        LeagueMessages.get(plugin, "clanleague.period.label.monthly"),
                        LeagueMessages.get(plugin, "clanleague.period.label.season"));
                String partialKey = signedPoints > 0 ? "clanleague.points.applied.partial"
                        : "clanleague.points.removed.partial";
                sender.sendMessage(LeagueMessages.format(plugin, partialKey,
                        displayPoints, tag, 1, 2, periodLabels));
                return;
            }
            sender.sendMessage(LeagueMessages.format(plugin, "clanleague.points.applied",
                    result.getEntries().size(), tag));
            return;
        }
        String key = messageKeyForResult(result);
        sender.sendMessage(LeagueMessages.get(plugin, key));
    }

    static String messageKeyForResult(LeaguePointsResult result) {
        switch (result.getStatus()) {
            case ALREADY_APPLIED:
                return "clanleague.points.already_applied";
            case CONFLICT:
                return "clanleague.points.conflict";
            case REJECTED:
                return result.getMessageKey() == null ? "clanleague.points.rejected" : result.getMessageKey();
            case TRANSIENT_FAILURE:
                return result.getMessageKey() == null ? "clanleague.points.transient" : result.getMessageKey();
            default:
                return "clanleague.points.rejected";
        }
    }
}

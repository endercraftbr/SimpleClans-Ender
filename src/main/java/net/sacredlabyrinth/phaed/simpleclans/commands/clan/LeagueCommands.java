package net.sacredlabyrinth.phaed.simpleclans.commands.clan;

import co.aikar.commands.BaseCommand;
import co.aikar.commands.annotation.CommandAlias;
import co.aikar.commands.annotation.CommandCompletion;
import co.aikar.commands.annotation.CommandPermission;
import co.aikar.commands.annotation.Description;
import co.aikar.commands.annotation.Name;
import co.aikar.commands.annotation.Subcommand;
import co.aikar.commands.annotation.Syntax;
import net.endercraft.clanleague.api.LeagueClanRef;
import net.endercraft.clanleague.api.LeaguePointsRequest;
import net.endercraft.clanleague.api.LeaguePointsResult;
import net.endercraft.clanleague.api.LeaguePointsStatus;
import net.endercraft.clanleague.api.LeagueScope;
import net.endercraft.clanleague.util.LeagueAppliedPeriods;
import net.sacredlabyrinth.phaed.simpleclans.ChatBlock;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.commands.ClanInput;
import net.sacredlabyrinth.phaed.simpleclans.league.ClanLeagueHook;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePlayerClanResolver;
import net.sacredlabyrinth.phaed.simpleclans.league.TournamentEligibility;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.TOURNAMENT_MIN_MEMBERSHIP_DAYS;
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
    @CommandCompletion("@clans @nothing MONTHLY|SEASON|BOTH @nothing")
    @Syntax("<tag> <points> <scope> <reason...>")
    @Description("{@@command.description.league.addpoints}")
    public void addPoints(CommandSender sender, @Name("tag") ClanInput clanInput,
                          int points, String scopeRaw, String[] reasonParts) {
        if (points == 0) {
            ChatBlock.sendMessage(sender, RED + lang("league.points.invalid", player(sender)));
            return;
        }
        changePoints(sender, clanInput.getClan(), Math.abs(points), scopeRaw, reasonParts);
    }

    @Subcommand("addpoints player")
    @CommandPermission("simpleclans.admin.league")
    @CommandCompletion("@players @nothing MONTHLY|SEASON|BOTH @nothing")
    @Syntax("<player> <points> <scope> <reason...>")
    @Description("{@@command.description.league.addpoints.player}")
    public void addPointsByPlayer(CommandSender sender, @Name("player") String playerName,
                                  int points, String scopeRaw, String[] reasonParts) {
        if (points == 0) {
            ChatBlock.sendMessage(sender, RED + lang("league.points.invalid", player(sender)));
            return;
        }
        changePointsForPlayer(sender, playerName, Math.abs(points), scopeRaw, reasonParts, false);
    }

    @Subcommand("addpoints tournament")
    @CommandPermission("simpleclans.admin.league")
    @CommandCompletion("@players @nothing MONTHLY|SEASON|BOTH @nothing")
    @Syntax("<player> <points> <scope> <reason...>")
    @Description("{@@command.description.league.addpoints.tournament}")
    public void addTournamentPoints(CommandSender sender, @Name("player") String playerName,
                                    int points, String scopeRaw, String[] reasonParts) {
        if (points == 0) {
            ChatBlock.sendMessage(sender, RED + lang("league.points.invalid", player(sender)));
            return;
        }
        changePointsForPlayer(sender, playerName, Math.abs(points), scopeRaw, reasonParts, true);
    }

    @Subcommand("removepoints")
    @CommandPermission("simpleclans.admin.league")
    @CommandCompletion("@clans @nothing MONTHLY|SEASON|BOTH @nothing")
    @Syntax("<tag> <points> <scope> <reason...>")
    @Description("{@@command.description.league.removepoints}")
    public void removePoints(CommandSender sender, @Name("tag") ClanInput clanInput,
                             int points, String scopeRaw, String[] reasonParts) {
        if (points == 0) {
            ChatBlock.sendMessage(sender, RED + lang("league.points.invalid", player(sender)));
            return;
        }
        changePoints(sender, clanInput.getClan(), -Math.abs(points), scopeRaw, reasonParts);
    }

    @Subcommand("removepoints player")
    @CommandPermission("simpleclans.admin.league")
    @CommandCompletion("@players @nothing MONTHLY|SEASON|BOTH @nothing")
    @Syntax("<player> <points> <scope> <reason...>")
    @Description("{@@command.description.league.removepoints.player}")
    public void removePointsByPlayer(CommandSender sender, @Name("player") String playerName,
                                     int points, String scopeRaw, String[] reasonParts) {
        if (points == 0) {
            ChatBlock.sendMessage(sender, RED + lang("league.points.invalid", player(sender)));
            return;
        }
        changePointsForPlayer(sender, playerName, -Math.abs(points), scopeRaw, reasonParts, false);
    }

    private void changePointsForPlayer(CommandSender sender, String playerName, int signedPoints,
                                       String scopeRaw, String[] reasonParts, boolean tournament) {
        ClanPlayer clanPlayer = LeaguePlayerClanResolver.resolveClanPlayer(
                clanManager, plugin.getStorageManager(), playerName);
        if (clanPlayer == null) {
            ChatBlock.sendMessage(sender, RED + lang("user.hasnt.played.before", player(sender)));
            return;
        }
        Clan clan = clanPlayer.getClan();
        if (clan == null) {
            ChatBlock.sendMessage(sender, RED + lang("player.not.a.member.of.any.clan", player(sender)));
            return;
        }
        changePoints(sender, clan, signedPoints, scopeRaw, reasonParts, tournament ? clanPlayer : null);
    }

    private void changePoints(CommandSender sender, Clan clan, int signedPoints,
                              String scopeRaw, String[] reasonParts) {
        changePoints(sender, clan, signedPoints, scopeRaw, reasonParts, null);
    }

    /**
     * @param tournamentPlayer set for tournament prizes, which require a minimum time in the clan
     */
    private void changePoints(CommandSender sender, Clan clan, int signedPoints,
                              String scopeRaw, String[] reasonParts, @Nullable ClanPlayer tournamentPlayer) {
        ClanLeagueHook hook = plugin.getClanLeagueHook();
        if (hook == null || !hook.isAvailable()) {
            ChatBlock.sendMessage(sender, RED + lang("league.disabled", player(sender)));
            return;
        }
        LeagueScope scope;
        try {
            scope = LeagueScope.valueOf(scopeRaw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            ChatBlock.sendMessage(sender, RED + lang("league.points.invalid", player(sender)));
            return;
        }
        String reason = joinReason(reasonParts);
        if (reason.isEmpty()) {
            ChatBlock.sendMessage(sender, RED + lang("league.points.invalid", player(sender)));
            return;
        }

        if (tournamentPlayer != null) {
            int minDays = plugin.getSettingsManager().getInt(TOURNAMENT_MIN_MEMBERSHIP_DAYS);
            if (!TournamentEligibility.isEligible(tournamentPlayer.getJoinDate(), System.currentTimeMillis(), minDays)) {
                refuseTournamentPoints(sender, tournamentPlayer, clan, signedPoints, reason, minDays);
                return;
            }
        }

        clanManager.ensureDatabaseIdAsync(clan, databaseId -> {
            if (databaseId <= 0) {
                ChatBlock.sendMessage(sender, RED + lang("league.clan.identity.missing", player(sender)));
                return;
            }
            String createdBy = sender.getName();
            String operationKey = "sc:" + UUID.randomUUID();
            LeagueClanRef clanRef = new LeagueClanRef(hook.localGroupId(), databaseId,
                    clan.getTag(), clan.getName());
            LeaguePointsRequest request = new LeaguePointsRequest(clanRef, signedPoints, scope, reason, createdBy, operationKey);
            CompletionStage<LeaguePointsResult> stage = hook.points().submit(request);
            int displayPoints = Math.abs(signedPoints);
            stage.whenComplete((result, error) -> plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (error != null || result == null) {
                    ChatBlock.sendMessage(sender, RED + lang("league.points.transient", player(sender)));
                    return;
                }
                if (result.getStatus() == LeaguePointsStatus.APPLIED
                        || result.getStatus() == LeaguePointsStatus.ALREADY_APPLIED) {
                    if (result.getEntries().isEmpty()) {
                        ChatBlock.sendMessage(sender, lang("league.points.no.periods", player(sender)));
                        return;
                    }
                    Player player = player(sender);
                    if (LeagueAppliedPeriods.isPartialBoth(scope, result.getEntries().size())) {
                        String periodLabels = LeagueAppliedPeriods.formatLabels(result.getEntries(),
                                lang("league.period.label.monthly", player),
                                lang("league.period.label.season", player));
                        String partialKey = signedPoints > 0 ? "league.points.applied.partial" : "league.points.removed.partial";
                        ChatBlock.sendMessage(sender, lang(partialKey, player,
                                clan.getTag(), displayPoints, scope.name(), 1, 2, periodLabels));
                        return;
                    }
                    String successKey = signedPoints > 0 ? "league.points.applied" : "league.points.removed";
                    ChatBlock.sendMessage(sender, lang(successKey, player(sender),
                            clan.getTag(), displayPoints, scope.name()));
                    return;
                }
                String key = result.getMessageKey() == null ? "league.points.rejected" : result.getMessageKey();
                ChatBlock.sendMessage(sender, RED + lang(key, player(sender)));
            }));
        });
    }

    /**
     * The points are dropped: neither the current clan nor a previous one receives them.
     */
    private void refuseTournamentPoints(CommandSender sender, ClanPlayer clanPlayer, Clan clan, int points,
                                        String reason, int minDays) {
        ChatBlock.sendMessage(sender, RED + lang("league.tournament.too.recent", player(sender),
                clanPlayer.getName(), clan.getTag(), minDays, points));
        plugin.getLogger().info(String.format(
                "Tournament points not credited: player=%s uuid=%s clan=%s joined=%s points=%d reason=%s",
                clanPlayer.getName(), clanPlayer.getUniqueId(), clan.getTag(),
                Instant.ofEpochMilli(clanPlayer.getJoinDate()), points, reason));
        // Delivered only if the player is online, on this server or elsewhere in the network
        ChatBlock.sendMessage(clanPlayer, RED + lang("league.tournament.too.recent.player", clanPlayer,
                points, minDays, clan.getTag()));
    }

    private static Player player(CommandSender sender) {
        return sender instanceof Player ? (Player) sender : null;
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

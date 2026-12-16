package net.sacredlabyrinth.phaed.simpleclans.managers;

import net.sacredlabyrinth.phaed.simpleclans.ChatBlock;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateService;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateSnapshotFactory;
import net.sacredlabyrinth.phaed.simpleclans.state.PlayerStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateMutationResult;
import net.sacredlabyrinth.phaed.simpleclans.state.StateMutationStatus;
import net.sacredlabyrinth.phaed.simpleclans.sync.state.ClanStateRuntime;
import net.sacredlabyrinth.phaed.simpleclans.sync.state.MainThreadReentrancy;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

public final class ClanStateMutationBridge {

    private static final long BLOCK_TIMEOUT_SECONDS = 30L;

    private ClanStateMutationBridge() {
    }

    public static long clanVersion(@NotNull SimpleClans plugin, @NotNull Clan clan) {
        return plugin.getClanManager().versionOf(StateAggregate.clan(clan.getDatabaseId()));
    }

    public static long playerVersion(@NotNull ClanPlayer cp) {
        return cp.getStateVersion();
    }

    public static @NotNull CompletionStage<StateMutationResult> createClan(
            @NotNull SimpleClans plugin,
            long clanId,
            @NotNull String colorTag,
            @NotNull String name,
            boolean verified,
            @NotNull UUID leaderUuid,
            @NotNull String leaderName) {
        return requireService(plugin).createClan(new ClanStateMutations.CreateClanMutation(
                clanId, colorTag, name, verified, leaderUuid, leaderName));
    }

    public static @NotNull CompletionStage<StateMutationResult> disbandClan(
            @NotNull SimpleClans plugin, @NotNull Clan clan) {
        return requireService(plugin).disbandClan(new ClanStateMutations.DisbandClanMutation(
                clan.getDatabaseId(), clanVersion(plugin, clan)));
    }

    public static @NotNull CompletionStage<StateMutationResult> applyMembershipAdd(
            @NotNull SimpleClans plugin, @NotNull Clan clan, @NotNull UUID playerUuid, @NotNull String playerName) {
        return requireService(plugin).addMember(new ClanStateMutations.AddMemberMutation(
                clan.getDatabaseId(), clanVersion(plugin, clan), playerUuid, playerName));
    }

    public static @NotNull CompletionStage<StateMutationResult> applyMembershipRemove(
            @NotNull SimpleClans plugin, @NotNull Clan clan, @NotNull UUID playerUuid) {
        return requireService(plugin).removeMember(new ClanStateMutations.RemoveMemberMutation(
                clan.getDatabaseId(), clanVersion(plugin, clan), playerUuid));
    }

    public static @NotNull CompletionStage<StateMutationResult> applyPromote(
            @NotNull SimpleClans plugin, @NotNull Clan clan, @NotNull UUID playerUuid) {
        return requireService(plugin).promote(new ClanStateMutations.PromoteMemberMutation(
                clan.getDatabaseId(), clanVersion(plugin, clan), playerUuid));
    }

    public static @NotNull CompletionStage<StateMutationResult> applyDemote(
            @NotNull SimpleClans plugin, @NotNull Clan clan, @NotNull UUID playerUuid) {
        return requireService(plugin).demote(new ClanStateMutations.DemoteMemberMutation(
                clan.getDatabaseId(), clanVersion(plugin, clan), playerUuid));
    }

    public static @NotNull CompletionStage<StateMutationResult> applySetTrusted(
            @NotNull SimpleClans plugin, @NotNull Clan clan, @NotNull UUID playerUuid, boolean trusted) {
        return requireService(plugin).setTrusted(new ClanStateMutations.SetTrustedMutation(
                clan.getDatabaseId(), clanVersion(plugin, clan), playerUuid, trusted));
    }

    public static @NotNull CompletionStage<StateMutationResult> applyAssignRank(
            @NotNull SimpleClans plugin, @NotNull Clan clan, @NotNull UUID playerUuid, @Nullable String rankId) {
        return requireService(plugin).assignRank(new ClanStateMutations.AssignRankMutation(
                clan.getDatabaseId(), clanVersion(plugin, clan), playerUuid, rankId));
    }

    public static @NotNull CompletionStage<StateMutationResult> applyUpdateClan(
            @NotNull SimpleClans plugin, @NotNull Clan clan) {
        long version = clanVersion(plugin, clan);
        ClanStateSnapshot snapshot = ClanStateSnapshotFactory.fromClan(clan, version);
        return requireService(plugin).updateClan(new ClanStateMutations.UpdateClanMutation(
                clan.getDatabaseId(), version, snapshot));
    }

    public static @NotNull CompletionStage<StateMutationResult> applyUpdateClans(
            @NotNull SimpleClans plugin, @NotNull Clan... clans) {
        return requireService(plugin).updateClans(Arrays.stream(clans)
                .map(clan -> {
                    long version = clanVersion(plugin, clan);
                    return new ClanStateMutations.UpdateClanMutation(
                            clan.getDatabaseId(), version, ClanStateSnapshotFactory.fromClan(clan, version));
                })
                .collect(java.util.stream.Collectors.toList()));
    }

    public static @NotNull CompletionStage<StateMutationResult> applyUpdatePlayer(
            @NotNull SimpleClans plugin, @NotNull ClanPlayer cp) {
        long version = playerVersion(cp);
        PlayerStateSnapshot snapshot = ClanStateSnapshotFactory.playerProfilePatch(cp, version);
        return requireService(plugin).updatePlayer(new ClanStateMutations.UpdatePlayerMutation(
                cp.getUniqueId(), version, snapshot));
    }

    public static @NotNull CompletionStage<StateMutationResult> insertPlayer(
            @NotNull SimpleClans plugin, @NotNull ClanPlayer cp) {
        PlayerStateSnapshot snapshot = ClanStateSnapshotFactory.fromClanPlayer(cp, 0L);
        return requireService(plugin).updatePlayer(new ClanStateMutations.UpdatePlayerMutation(
                cp.getUniqueId(), 0L, snapshot));
    }

    public static void runAsync(
            @NotNull SimpleClans plugin,
            @Nullable CommandSender sender,
            @NotNull CompletionStage<StateMutationResult> stage,
            @NotNull Runnable onSuccess) {
        stage.whenComplete((result, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (error != null) {
                plugin.getLogger().warning("Clan state mutation failed: " + error.getMessage());
                reportFailure(sender, StateMutationResult.unavailable(error.getMessage()));
                return;
            }
            if (result.getStatus() == StateMutationStatus.APPLIED) {
                onSuccess.run();
            } else {
                reportFailure(sender, result);
            }
        }));
    }

    public static void runAsync(
            @NotNull SimpleClans plugin,
            @Nullable CommandSender sender,
            @NotNull CompletionStage<StateMutationResult> stage,
            @NotNull Consumer<StateMutationResult> onComplete) {
        stage.whenComplete((result, error) -> Bukkit.getScheduler().runTask(plugin, () -> {
            if (error != null) {
                plugin.getLogger().warning("Clan state mutation failed: " + error.getMessage());
                StateMutationResult failure = StateMutationResult.unavailable(error.getMessage());
                reportFailure(sender, failure);
                onComplete.accept(failure);
                return;
            }
            if (result.getStatus() != StateMutationStatus.APPLIED) {
                reportFailure(sender, result);
            }
            onComplete.accept(result);
        }));
    }

    public static @NotNull StateMutationResult runBlocking(
            @NotNull SimpleClans plugin,
            @NotNull CompletionStage<StateMutationResult> stage) {
        try {
            if (Bukkit.isPrimaryThread()) {
                return MainThreadReentrancy.await(
                        stage.toCompletableFuture(), BLOCK_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            }
            return stage.toCompletableFuture().get(BLOCK_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (Exception ex) {
            plugin.getLogger().warning("Clan state mutation failed: " + ex.getMessage());
            return StateMutationResult.unavailable(ex.getMessage());
        }
    }

    public static boolean runBlockingSuccess(
            @NotNull SimpleClans plugin,
            @NotNull CompletionStage<StateMutationResult> stage) {
        return rosterMutationSucceeded(runBlocking(plugin, stage));
    }

    public static boolean rosterMutationSucceeded(@NotNull StateMutationResult result) {
        return result.getStatus() == StateMutationStatus.APPLIED
                || result.getStatus() == StateMutationStatus.COMMITTED_NOT_CONVERGED;
    }

    public static boolean reconcileCommittedClanProjection(
            @NotNull SimpleClans plugin, long clanId, @NotNull StateMutationResult result) {
        if (result.getStatus() != StateMutationStatus.COMMITTED_NOT_CONVERGED) {
            return true;
        }
        ClanStateRuntime runtime = plugin.getClanStateRuntime();
        if (runtime == null) {
            return false;
        }
        return runtime.reconcileClanProjection(clanId);
    }

    public static void reportFailure(@Nullable CommandSender sender, @NotNull StateMutationResult result) {
        if (sender == null) {
            return;
        }
        String key;
        switch (result.getStatus()) {
            case UNAVAILABLE:
            case COMMITTED_NOT_CONVERGED:
                key = "state.sync.unavailable";
                break;
            case REJECTED:
            default:
                key = "state.sync.unavailable";
                break;
        }
        ChatBlock.sendMessage(sender, lang(key, sender));
    }

    private static @NotNull ClanStateService requireService(@NotNull SimpleClans plugin) {
        ClanStateService service = plugin.getClanStateService();
        if (service == null) {
            return new UnconfiguredClanStateService();
        }
        return service;
    }

    private static final class UnconfiguredClanStateService implements ClanStateService {
        private final CompletableFuture<StateMutationResult> unavailable =
                CompletableFuture.completedFuture(StateMutationResult.unavailable("not configured"));

        @Override
        public CompletionStage<StateMutationResult> createClan(ClanStateMutations.CreateClanMutation mutation) {
            return unavailable;
        }

        @Override
        public CompletionStage<StateMutationResult> disbandClan(ClanStateMutations.DisbandClanMutation mutation) {
            return unavailable;
        }

        @Override
        public CompletionStage<StateMutationResult> addMember(ClanStateMutations.AddMemberMutation mutation) {
            return unavailable;
        }

        @Override
        public CompletionStage<StateMutationResult> removeMember(ClanStateMutations.RemoveMemberMutation mutation) {
            return unavailable;
        }

        @Override
        public CompletionStage<StateMutationResult> promote(ClanStateMutations.PromoteMemberMutation mutation) {
            return unavailable;
        }

        @Override
        public CompletionStage<StateMutationResult> demote(ClanStateMutations.DemoteMemberMutation mutation) {
            return unavailable;
        }

        @Override
        public CompletionStage<StateMutationResult> setTrusted(ClanStateMutations.SetTrustedMutation mutation) {
            return unavailable;
        }

        @Override
        public CompletionStage<StateMutationResult> assignRank(ClanStateMutations.AssignRankMutation mutation) {
            return unavailable;
        }

        @Override
        public CompletionStage<StateMutationResult> updateClan(ClanStateMutations.UpdateClanMutation mutation) {
            return unavailable;
        }

        @Override
        public CompletionStage<StateMutationResult> updateClans(
                java.util.List<ClanStateMutations.UpdateClanMutation> mutations) {
            return unavailable;
        }

        @Override
        public CompletionStage<StateMutationResult> updatePlayer(ClanStateMutations.UpdatePlayerMutation mutation) {
            return unavailable;
        }
    }
}

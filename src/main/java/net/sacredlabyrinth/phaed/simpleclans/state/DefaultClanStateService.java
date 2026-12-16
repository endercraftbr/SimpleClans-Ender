package net.sacredlabyrinth.phaed.simpleclans.state;

import net.sacredlabyrinth.phaed.simpleclans.Helper;
import org.jetbrains.annotations.NotNull;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;

import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.AddMemberMutation;
import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.AssignRankMutation;
import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.CreateClanMutation;
import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.DemoteMemberMutation;
import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.DisbandClanMutation;
import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.PromoteMemberMutation;
import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.RemoveMemberMutation;
import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.SetTrustedMutation;
import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.UpdateClanMutation;
import static net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations.UpdatePlayerMutation;

public final class DefaultClanStateService implements ClanStateService {

    private final ClanStateRepository repository;
    private final ClanStateCoordinator coordinator;
    private final Executor jdbcExecutor;

    public DefaultClanStateService(
            @NotNull ClanStateRepository repository,
            @NotNull ClanStateCoordinator coordinator,
            @NotNull Executor jdbcExecutor) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.coordinator = Objects.requireNonNull(coordinator, "coordinator");
        this.jdbcExecutor = Objects.requireNonNull(jdbcExecutor, "jdbcExecutor");
    }

    @Override
    public CompletionStage<StateMutationResult> createClan(CreateClanMutation mutation) {
        return CompletableFuture.supplyAsync(() -> {
            long now = System.currentTimeMillis();
            String tag = Helper.stripTag(mutation.getColorTag());
            ClanMemberSnapshot leader = new ClanMemberSnapshot(
                    mutation.getLeaderUuid(),
                    mutation.getLeaderName(),
                    true,
                    true,
                    "",
                    now,
                    tag);
            ClanStateSnapshot snapshot = new ClanStateSnapshot(
                    mutation.getClanId(),
                    mutation.isVerified(),
                    tag,
                    mutation.getColorTag(),
                    mutation.getName(),
                    "",
                    false,
                    now,
                    now,
                    "",
                    "",
                    "",
                    "",
                    false,
                    0.0,
                    "",
                    null,
                    0L,
                    java.util.Collections.singletonList(leader));
            return ClanStateCommand.insert(snapshot);
        }, jdbcExecutor).thenCompose(coordinator::mutateClan);
    }

    @Override
    public CompletionStage<StateMutationResult> disbandClan(DisbandClanMutation mutation) {
        return CompletableFuture.supplyAsync(() ->
                ClanStateCommand.delete(mutation.getClanId(), mutation.getExpectedVersion()), jdbcExecutor)
                .thenCompose(coordinator::mutateClan);
    }

    @Override
    public CompletionStage<StateMutationResult> addMember(AddMemberMutation mutation) {
        return CompletableFuture.supplyAsync(() -> {
            Optional<ClanStateSnapshot> current = loadClan(mutation.getClanId());
            if (!current.isPresent()) {
                return rejectedCommand("clan not found");
            }
            ClanStateSnapshot clan = current.get();
            if (clan.getStateVersion() != mutation.getExpectedVersion()) {
                return rejectedCommand("stale clan version");
            }
            for (ClanMemberSnapshot member : clan.getRoster()) {
                if (member.getPlayerUuid().equals(mutation.getPlayerUuid())) {
                    return rejectedCommand("player already in clan");
                }
            }
            List<ClanMemberSnapshot> roster = new ArrayList<>(clan.getRoster());
            roster.add(new ClanMemberSnapshot(
                    mutation.getPlayerUuid(),
                    mutation.getPlayerName(),
                    false,
                    false,
                    "",
                    System.currentTimeMillis(),
                    clan.getTag()));
            return ClanStateCommand.update(withRoster(clan, roster), mutation.getExpectedVersion());
        }, jdbcExecutor).thenCompose(command -> {
            if (command instanceof RejectedCommand) {
                return CompletableFuture.completedFuture(((RejectedCommand) command).result);
            }
            return coordinator.mutateClan((ClanStateCommand) command);
        });
    }

    @Override
    public CompletionStage<StateMutationResult> removeMember(RemoveMemberMutation mutation) {
        return updateRoster(mutation.getClanId(), mutation.getExpectedVersion(), roster -> {
            boolean removed = roster.removeIf(member -> member.getPlayerUuid().equals(mutation.getPlayerUuid()));
            if (!removed) {
                throw new MutationValidationException("player not in clan");
            }
        });
    }

    @Override
    public CompletionStage<StateMutationResult> promote(PromoteMemberMutation mutation) {
        return updateMember(mutation.getClanId(), mutation.getExpectedVersion(), mutation.getPlayerUuid(),
                member -> new ClanMemberSnapshot(
                        member.getPlayerUuid(),
                        member.getName(),
                        true,
                        true,
                        member.getRankId(),
                        member.getJoinDate(),
                        member.getClanTag()));
    }

    @Override
    public CompletionStage<StateMutationResult> demote(DemoteMemberMutation mutation) {
        return updateMember(mutation.getClanId(), mutation.getExpectedVersion(), mutation.getPlayerUuid(),
                member -> new ClanMemberSnapshot(
                        member.getPlayerUuid(),
                        member.getName(),
                        false,
                        member.isTrusted(),
                        member.getRankId(),
                        member.getJoinDate(),
                        member.getClanTag()));
    }

    @Override
    public CompletionStage<StateMutationResult> setTrusted(SetTrustedMutation mutation) {
        return updateMember(mutation.getClanId(), mutation.getExpectedVersion(), mutation.getPlayerUuid(),
                member -> new ClanMemberSnapshot(
                        member.getPlayerUuid(),
                        member.getName(),
                        member.isLeader(),
                        mutation.isTrusted(),
                        member.getRankId(),
                        member.getJoinDate(),
                        member.getClanTag()));
    }

    @Override
    public CompletionStage<StateMutationResult> assignRank(AssignRankMutation mutation) {
        return updateMember(mutation.getClanId(), mutation.getExpectedVersion(), mutation.getPlayerUuid(),
                member -> new ClanMemberSnapshot(
                        member.getPlayerUuid(),
                        member.getName(),
                        member.isLeader(),
                        member.isTrusted(),
                        mutation.getRankId(),
                        member.getJoinDate(),
                        member.getClanTag()));
    }

    @Override
    public CompletionStage<StateMutationResult> updateClans(List<UpdateClanMutation> mutations) {
        if (mutations.isEmpty()) {
            return CompletableFuture.completedFuture(StateMutationResult.rejected("no mutations"));
        }
        if (mutations.size() == 1) {
            return updateClan(mutations.get(0));
        }
        return CompletableFuture.supplyAsync(() -> {
            List<ClanStateCommand> commands = new ArrayList<>();
            for (UpdateClanMutation mutation : mutations) {
                Optional<ClanStateSnapshot> current = loadClan(mutation.getClanId());
                if (!current.isPresent()) {
                    return rejectedCommand("clan not found: " + mutation.getClanId());
                }
                if (current.get().getStateVersion() != mutation.getExpectedVersion()) {
                    return rejectedCommand("stale clan version");
                }
                ClanStateSnapshot patch = mutation.getSnapshot();
                ClanStateSnapshot merged = new ClanStateSnapshot(
                        mutation.getClanId(),
                        patch.isVerified(),
                        patch.getTag(),
                        patch.getColorTag(),
                        patch.getName(),
                        patch.getDescription(),
                        patch.isFriendlyFire(),
                        patch.getFounded(),
                        patch.getLastUsed(),
                        patch.getPackedAllies(),
                        patch.getPackedRivals(),
                        patch.getPackedBb(),
                        patch.getFlags(),
                        patch.isFeeEnabled(),
                        patch.getFeeValue(),
                        patch.getRanksJson(),
                        patch.getBannerYaml(),
                        mutation.getExpectedVersion(),
                        current.get().getRoster());
                commands.add(ClanStateCommand.update(merged, mutation.getExpectedVersion()));
            }
            return commands;
        }, jdbcExecutor).thenCompose(commandOrCommands -> {
            if (commandOrCommands instanceof RejectedCommand) {
                return CompletableFuture.completedFuture(((RejectedCommand) commandOrCommands).result);
            }
            @SuppressWarnings("unchecked")
            List<ClanStateCommand> commands = (List<ClanStateCommand>) commandOrCommands;
            return coordinator.mutateClans(commands);
        });
    }

    @Override
    public CompletionStage<StateMutationResult> updateClan(UpdateClanMutation mutation) {
        return CompletableFuture.supplyAsync(() -> {
            Optional<ClanStateSnapshot> current = loadClan(mutation.getClanId());
            if (!current.isPresent()) {
                return rejectedCommand("clan not found");
            }
            if (current.get().getStateVersion() != mutation.getExpectedVersion()) {
                return rejectedCommand("stale clan version");
            }
            ClanStateSnapshot patch = mutation.getSnapshot();
            ClanStateSnapshot merged = new ClanStateSnapshot(
                    mutation.getClanId(),
                    patch.isVerified(),
                    patch.getTag(),
                    patch.getColorTag(),
                    patch.getName(),
                    patch.getDescription(),
                    patch.isFriendlyFire(),
                    patch.getFounded(),
                    patch.getLastUsed(),
                    patch.getPackedAllies(),
                    patch.getPackedRivals(),
                    patch.getPackedBb(),
                    patch.getFlags(),
                    patch.isFeeEnabled(),
                    patch.getFeeValue(),
                    patch.getRanksJson(),
                    patch.getBannerYaml(),
                    mutation.getExpectedVersion(),
                    current.get().getRoster());
            return ClanStateCommand.update(merged, mutation.getExpectedVersion());
        }, jdbcExecutor).thenCompose(command -> {
            if (command instanceof RejectedCommand) {
                return CompletableFuture.completedFuture(((RejectedCommand) command).result);
            }
            return coordinator.mutateClan((ClanStateCommand) command);
        });
    }

    @Override
    public CompletionStage<StateMutationResult> updatePlayer(UpdatePlayerMutation mutation) {
        return CompletableFuture.supplyAsync(() -> {
            if (!mutation.getSnapshot().getUuid().equals(mutation.getPlayerUuid())) {
                return rejectedCommand("snapshot uuid mismatch");
            }
            if (mutation.getExpectedVersion() == 0L) {
                return PlayerStateCommand.insert(mutation.getSnapshot());
            }
            return PlayerStateCommand.update(mutation.getSnapshot(), mutation.getExpectedVersion());
        }, jdbcExecutor).thenCompose(command -> {
            if (command instanceof RejectedCommand) {
                return CompletableFuture.completedFuture(((RejectedCommand) command).result);
            }
            if (command instanceof PlayerStateCommand) {
                return coordinator.mutatePlayer((PlayerStateCommand) command);
            }
            return coordinator.mutateClan((ClanStateCommand) command);
        });
    }

    private CompletionStage<StateMutationResult> updateMember(
            long clanId,
            long expectedVersion,
            UUID playerUuid,
            MemberTransform transform) {
        return updateRoster(clanId, expectedVersion, roster -> {
            for (int index = 0; index < roster.size(); index++) {
                ClanMemberSnapshot member = roster.get(index);
                if (member.getPlayerUuid().equals(playerUuid)) {
                    roster.set(index, transform.apply(member));
                    return;
                }
            }
            throw new MutationValidationException("player not in clan");
        });
    }

    private CompletionStage<StateMutationResult> updateRoster(
            long clanId,
            long expectedVersion,
            RosterTransform transform) {
        return CompletableFuture.supplyAsync(() -> {
            Optional<ClanStateSnapshot> current = loadClan(clanId);
            if (!current.isPresent()) {
                return rejectedCommand("clan not found");
            }
            ClanStateSnapshot clan = current.get();
            if (clan.getStateVersion() != expectedVersion) {
                return rejectedCommand("stale clan version");
            }
            List<ClanMemberSnapshot> roster = new ArrayList<>(clan.getRoster());
            try {
                transform.apply(roster);
            } catch (MutationValidationException ex) {
                return rejectedCommand(ex.getMessage());
            }
            return ClanStateCommand.update(withRoster(clan, roster), expectedVersion);
        }, jdbcExecutor).thenCompose(command -> {
            if (command instanceof RejectedCommand) {
                return CompletableFuture.completedFuture(((RejectedCommand) command).result);
            }
            return coordinator.mutateClan((ClanStateCommand) command);
        });
    }

    private Optional<ClanStateSnapshot> loadClan(long clanId) {
        try {
            return repository.loadClan(clanId);
        } catch (SQLException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static ClanStateSnapshot withRoster(ClanStateSnapshot clan, List<ClanMemberSnapshot> roster) {
        return new ClanStateSnapshot(
                clan.getClanId(),
                clan.isVerified(),
                clan.getTag(),
                clan.getColorTag(),
                clan.getName(),
                clan.getDescription(),
                clan.isFriendlyFire(),
                clan.getFounded(),
                clan.getLastUsed(),
                clan.getPackedAllies(),
                clan.getPackedRivals(),
                clan.getPackedBb(),
                clan.getFlags(),
                clan.isFeeEnabled(),
                clan.getFeeValue(),
                clan.getRanksJson(),
                clan.getBannerYaml(),
                clan.getStateVersion(),
                roster);
    }

    private static Object rejectedCommand(String message) {
        return new RejectedCommand(StateMutationResult.rejected(message));
    }

    @FunctionalInterface
    private interface RosterTransform {
        void apply(List<ClanMemberSnapshot> roster);
    }

    @FunctionalInterface
    private interface MemberTransform {
        ClanMemberSnapshot apply(ClanMemberSnapshot member);
    }

    private static final class RejectedCommand {
        private final StateMutationResult result;

        private RejectedCommand(StateMutationResult result) {
            this.result = result;
        }
    }

    private static final class MutationValidationException extends RuntimeException {
        private MutationValidationException(String message) {
            super(message);
        }
    }
}

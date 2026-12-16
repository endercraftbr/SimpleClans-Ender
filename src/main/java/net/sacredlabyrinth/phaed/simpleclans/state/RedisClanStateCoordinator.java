package net.sacredlabyrinth.phaed.simpleclans.state;

import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateRepository;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateProjection;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.PlayerStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregateType;
import net.sacredlabyrinth.phaed.simpleclans.state.StateCommit;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEventType;
import net.sacredlabyrinth.phaed.simpleclans.state.StateMutationResult;
import net.sacredlabyrinth.phaed.simpleclans.state.StateMutationStatus;
import net.sacredlabyrinth.phaed.simpleclans.sync.state.BarrierResult;
import net.sacredlabyrinth.phaed.simpleclans.sync.state.StateSyncBarrier;
import org.jetbrains.annotations.NotNull;

import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;

public final class RedisClanStateCoordinator implements ClanStateCoordinator {

    private final ClanStateRepository repository;
    private final ClanStateProjection projection;
    private final StateSyncBarrier barrier;
    private final String groupId;
    private final Duration lockTtl;
    private final Executor jdbcExecutor;
    private final Executor mainThreadExecutor;

    public RedisClanStateCoordinator(
            @NotNull ClanStateRepository repository,
            @NotNull ClanStateProjection projection,
            @NotNull StateSyncBarrier barrier,
            @NotNull String groupId,
            @NotNull Duration lockTtl,
            @NotNull Executor jdbcExecutor,
            @NotNull Executor mainThreadExecutor) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.projection = Objects.requireNonNull(projection, "projection");
        this.barrier = Objects.requireNonNull(barrier, "barrier");
        this.groupId = Objects.requireNonNull(groupId, "groupId");
        this.lockTtl = Objects.requireNonNull(lockTtl, "lockTtl");
        this.jdbcExecutor = Objects.requireNonNull(jdbcExecutor, "jdbcExecutor");
        this.mainThreadExecutor = Objects.requireNonNull(mainThreadExecutor, "mainThreadExecutor");
    }

    @Override
    public CompletionStage<StateMutationResult> mutateClan(ClanStateCommand command) {
        StateAggregate aggregate = StateAggregate.clan(command.getClanId());
        return executeBarrier(aggregate, command.getExpectedVersion(), () -> repository.mutateClan(command));
    }

    @Override
    public CompletionStage<StateMutationResult> mutateClans(List<ClanStateCommand> commands) {
        if (commands.isEmpty()) {
            return CompletableFuture.completedFuture(StateMutationResult.rejected("no commands"));
        }
        StateAggregate aggregate = StateAggregate.clan(commands.get(0).getClanId());
        long expectedVersion = commands.get(0).getExpectedVersion();
        return executeBarrier(aggregate, expectedVersion, () -> {
            List<StateCommit> commits = repository.mutateClans(commands);
            if (commits.isEmpty()) {
                throw new StateMutationRejectedException(StateMutationResult.rejected("no commits"));
            }
            StateCommit first = commits.get(0);
            if (!first.isApplied()) {
                throw new StateMutationRejectedException(toRejected(first));
            }
            for (StateCommit commit : commits) {
                if (!commit.isApplied()) {
                    throw new StateMutationRejectedException(toRejected(commit));
                }
            }
            return commits.get(commits.size() - 1);
        });
    }

    @Override
    public CompletionStage<StateMutationResult> mutatePlayer(PlayerStateCommand command) {
        StateAggregate aggregate = StateAggregate.player(command.getUuid());
        return executeBarrier(aggregate, command.getExpectedVersion(), () -> repository.mutatePlayer(command));
    }

    private CompletionStage<StateMutationResult> executeBarrier(
            StateAggregate aggregate,
            long expectedVersion,
            SqlMutation mutation) {
        UUID lockToken = UUID.randomUUID();
        AtomicReference<StateCommit> committed = new AtomicReference<>();
        return barrier.execute(groupId, aggregate, lockToken, lockTtl, expectedVersion, () -> {
            StateCommit commit;
            try {
                commit = mutation.run();
            } catch (SQLException ex) {
                throw new IllegalStateException(ex.getMessage(), ex);
            }
            if (!commit.isApplied()) {
                throw new StateMutationRejectedException(toRejected(commit));
            }
            committed.set(commit);
            return toSnapshotEvent(commit, groupId);
        }).thenCompose(barrierResult -> finishBarrierResult(barrierResult, committed.get()));
    }

    private CompletionStage<StateMutationResult> finishBarrierResult(
            BarrierResult barrierResult,
            StateCommit committed) {
        if (barrierResult.getStatus() == StateMutationStatus.APPLIED) {
            if (committed == null) {
                return CompletableFuture.completedFuture(
                        StateMutationResult.unavailable("barrier applied without commit"));
            }
            CompletableFuture<StateMutationResult> future = new CompletableFuture<>();
            mainThreadExecutor.execute(() -> {
                try {
                    applyCommit(committed);
                    future.complete(StateMutationResult.applied(committed.getEventId(), committed.getNewVersion()));
                } catch (Exception ex) {
                    future.complete(StateMutationResult.committedNotConverged(
                            committed.getEventId(),
                            committed.getNewVersion(),
                            ex.getMessage()));
                }
            });
            return future;
        }
        if (barrierResult.getStatus() == StateMutationStatus.COMMITTED_NOT_CONVERGED && committed != null) {
            return CompletableFuture.completedFuture(StateMutationResult.committedNotConverged(
                    committed.getEventId(),
                    committed.getNewVersion(),
                    barrierResult.getErrorMessage()));
        }
        if (barrierResult.getStatus() == StateMutationStatus.REJECTED) {
            return CompletableFuture.completedFuture(StateMutationResult.rejected(barrierResult.getErrorMessage()));
        }
        return CompletableFuture.completedFuture(StateMutationResult.unavailable(barrierResult.getErrorMessage()));
    }

    private void applyCommit(StateCommit commit) {
        String payload = commit.getPayloadJson();
        if (payload == null || payload.isEmpty()) {
            projection.delete(commit.getAggregate(), commit.getNewVersion());
            return;
        }
        if (commit.getAggregate().getType() == StateAggregateType.CLAN) {
            projection.replace(ClanStateSnapshot.fromJson(payload));
        } else {
            projection.replace(PlayerStateSnapshot.fromJson(payload));
        }
    }

    private static StateEvent toSnapshotEvent(StateCommit commit, String groupId) {
        String payload = commit.getPayloadJson() == null ? "" : commit.getPayloadJson();
        StateEventType type = payload.isEmpty() ? StateEventType.DELETE : StateEventType.SNAPSHOT;
        return new StateEvent(
                commit.getEventId(),
                groupId,
                commit.getAggregate(),
                commit.getNewVersion(),
                type,
                payload,
                System.currentTimeMillis());
    }

    private static StateMutationResult toRejected(StateCommit commit) {
        return StateMutationResult.rejected("expected version " + commit.getNewVersion());
    }

    @FunctionalInterface
    private interface SqlMutation {
        StateCommit run() throws SQLException;
    }

    private static final class StateMutationRejectedException extends RuntimeException {
        private final StateMutationResult result;

        private StateMutationRejectedException(StateMutationResult result) {
            super(result.getErrorMessage());
            this.result = result;
        }
    }
}

package net.sacredlabyrinth.phaed.simpleclans.state;

import org.jetbrains.annotations.NotNull;

import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;

public final class LocalClanStateCoordinator implements ClanStateCoordinator {

    private final ClanStateRepository repository;
    private final ClanStateProjection projection;
    private final Executor jdbcExecutor;
    private final Executor mainThreadExecutor;

    public LocalClanStateCoordinator(
            @NotNull ClanStateRepository repository,
            @NotNull ClanStateProjection projection,
            @NotNull Executor jdbcExecutor,
            @NotNull Executor mainThreadExecutor) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.projection = Objects.requireNonNull(projection, "projection");
        this.jdbcExecutor = Objects.requireNonNull(jdbcExecutor, "jdbcExecutor");
        this.mainThreadExecutor = Objects.requireNonNull(mainThreadExecutor, "mainThreadExecutor");
    }

    @Override
    public CompletionStage<StateMutationResult> mutateClan(ClanStateCommand command) {
        return CompletableFuture
                .supplyAsync(() -> safeMutate(() -> repository.mutateClan(command)), jdbcExecutor)
                .thenCompose(this::finishCommit);
    }

    @Override
    public CompletionStage<StateMutationResult> mutateClans(List<ClanStateCommand> commands) {
        return CompletableFuture
                .supplyAsync(() -> safeMutateList(() -> repository.mutateClans(commands)), jdbcExecutor)
                .thenCompose(this::finishCommits);
    }

    @Override
    public CompletionStage<StateMutationResult> mutatePlayer(PlayerStateCommand command) {
        return CompletableFuture
                .supplyAsync(() -> safeMutate(() -> repository.mutatePlayer(command)), jdbcExecutor)
                .thenCompose(this::finishCommit);
    }

    private CompletionStage<StateMutationResult> finishCommits(MutationOutcome<List<StateCommit>> outcome) {
        if (outcome.errorResult != null) {
            return CompletableFuture.completedFuture(outcome.errorResult);
        }
        return finishCommits(outcome.value);
    }

    private CompletionStage<StateMutationResult> finishCommit(MutationOutcome<StateCommit> outcome) {
        if (outcome.errorResult != null) {
            return CompletableFuture.completedFuture(outcome.errorResult);
        }
        return finishCommit(outcome.value);
    }

    private static <T> MutationOutcome<T> safeMutate(SqlSupplier<T> supplier) {
        try {
            return MutationOutcome.success(supplier.get());
        } catch (SQLException ex) {
            return MutationOutcome.failure(StateMutationResult.unavailable(ex.getMessage()));
        }
    }

    private static <T> MutationOutcome<T> safeMutateList(SqlSupplier<T> supplier) {
        return safeMutate(supplier);
    }

    @FunctionalInterface
    private interface SqlSupplier<T> {
        T get() throws SQLException;
    }

    private static final class MutationOutcome<T> {
        private final T value;
        private final StateMutationResult errorResult;

        private MutationOutcome(T value, StateMutationResult errorResult) {
            this.value = value;
            this.errorResult = errorResult;
        }

        private static <T> MutationOutcome<T> success(T value) {
            return new MutationOutcome<>(value, null);
        }

        private static <T> MutationOutcome<T> failure(StateMutationResult result) {
            return new MutationOutcome<>(null, result);
        }
    }

    private CompletionStage<StateMutationResult> finishCommits(List<StateCommit> commits) {
        if (commits.isEmpty()) {
            return CompletableFuture.completedFuture(StateMutationResult.rejected("no commands applied"));
        }
        StateCommit first = commits.get(0);
        if (!first.isApplied()) {
            return CompletableFuture.completedFuture(toResult(first));
        }
        CompletableFuture<StateMutationResult> future = new CompletableFuture<>();
        mainThreadExecutor.execute(() -> {
            try {
                for (StateCommit commit : commits) {
                    applyCommit(commit);
                }
                StateCommit last = commits.get(commits.size() - 1);
                future.complete(StateMutationResult.applied(last.getEventId(), last.getNewVersion()));
            } catch (Exception ex) {
                future.complete(StateMutationResult.committedNotConverged(
                        first.getEventId(),
                        first.getNewVersion(),
                        ex.getMessage()));
            }
        });
        return future;
    }

    private CompletionStage<StateMutationResult> finishCommit(StateCommit commit) {
        if (!commit.isApplied()) {
            return CompletableFuture.completedFuture(toResult(commit));
        }
        CompletableFuture<StateMutationResult> future = new CompletableFuture<>();
        mainThreadExecutor.execute(() -> {
            try {
                applyCommit(commit);
                future.complete(StateMutationResult.applied(commit.getEventId(), commit.getNewVersion()));
            } catch (Exception ex) {
                future.complete(StateMutationResult.committedNotConverged(
                        commit.getEventId(),
                        commit.getNewVersion(),
                        ex.getMessage()));
            }
        });
        return future;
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

    private static StateMutationResult toResult(StateCommit commit) {
        if (commit.getStatus() == StateMutationStatus.REJECTED) {
            return StateMutationResult.rejected("expected version " + commit.getNewVersion());
        }
        return StateMutationResult.unavailable("mutation not applied");
    }
}

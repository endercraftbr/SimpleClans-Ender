package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.sync.state.ClanStateTransport;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;

public final class ConsistentRemoteClanSnapshotLoader {

    private static final int MAX_ATTEMPTS = 3;

    private final RemoteClanSnapshotSource snapshotSource;
    private final ClanStateTransport transport;

    public ConsistentRemoteClanSnapshotLoader(
            @NotNull RemoteClanSnapshotSource snapshotSource,
            @NotNull ClanStateTransport transport) {
        this.snapshotSource = Objects.requireNonNull(snapshotSource, "snapshotSource");
        this.transport = Objects.requireNonNull(transport, "transport");
    }

    public CompletionStage<ClanStateSnapshot> loadConsistent(@NotNull String groupId, long clanId) {
        Objects.requireNonNull(groupId, "groupId");
        return attempt(groupId, clanId, 0);
    }

    private CompletionStage<ClanStateSnapshot> attempt(String groupId, long clanId, int attempt) {
        StateAggregate aggregate = StateAggregate.clan(groupId, clanId);
        return transport.hasOpenFence(aggregate).thenCompose(fenced -> {
            if (Boolean.TRUE.equals(fenced)) {
                return retryOrFail(groupId, clanId, attempt);
            }
            return snapshotSource.loadClanSnapshot(groupId, clanId).thenCompose(snapshot -> {
                if (snapshot == null) {
                    return CompletableFuture.completedFuture(null);
                }
                return transport.latestReleasedVersion(aggregate).thenCompose(released -> {
                    if (snapshot.getStateVersion() < released) {
                        return retryOrFail(groupId, clanId, attempt);
                    }
                    return transport.hasOpenFence(aggregate).thenCompose(stillFenced -> {
                        if (Boolean.TRUE.equals(stillFenced) || snapshot.getStateVersion() < released) {
                            return retryOrFail(groupId, clanId, attempt);
                        }
                        return CompletableFuture.completedFuture(snapshot);
                    });
                });
            });
        });
    }

    private CompletionStage<ClanStateSnapshot> retryOrFail(String groupId, long clanId, int attempt) {
        if (attempt + 1 >= MAX_ATTEMPTS) {
            return CompletableFuture.completedFuture(null);
        }
        CompletableFuture<ClanStateSnapshot> delayed = new CompletableFuture<>();
        CompletableFuture.delayedExecutor(25L, TimeUnit.MILLISECONDS).execute(() ->
                attempt(groupId, clanId, attempt + 1).whenComplete((value, error) -> {
                    if (error != null) {
                        delayed.completeExceptionally(error);
                    } else {
                        delayed.complete(value);
                    }
                }));
        return delayed;
    }
}

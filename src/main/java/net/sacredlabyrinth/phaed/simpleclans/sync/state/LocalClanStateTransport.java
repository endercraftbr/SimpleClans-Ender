package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;

import java.time.Duration;
import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Local-only transport for single-instance deployments without Redis state sync.
 */
public final class LocalClanStateTransport implements ClanStateTransport {

    private volatile StateEventHandler handler;

    @Override
    public void start(StateEventHandler handler) {
        this.handler = handler;
    }

    @Override
    public CompletableFuture<Set<InstanceLease>> requiredInstances(StateAggregate aggregate) {
        return CompletableFuture.completedFuture(Collections.emptySet());
    }

    @Override
    public CompletableFuture<Boolean> acquireWriteLock(StateAggregate aggregate, UUID token, Duration ttl) {
        return CompletableFuture.completedFuture(true);
    }

    @Override
    public CompletableFuture<Void> renewWriteLock(StateAggregate aggregate, UUID token, Duration ttl) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> releaseWriteLock(StateAggregate aggregate, UUID token) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<String> publish(StateEvent event) {
        StateEventHandler current = handler;
        if (current != null) {
            current.onEvent(event);
        }
        return CompletableFuture.completedFuture("local-0");
    }

    @Override
    public CompletableFuture<Void> acknowledge(UUID eventId, String serverId, long version) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Set<String>> acknowledgements(UUID eventId) {
        return CompletableFuture.completedFuture(Collections.singleton(serverId()));
    }

    @Override
    public CompletableFuture<Void> publishLease(InstanceLease lease) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> removeLease(String serverId) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> observe(StateAggregate aggregate, String serverId) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Void> stopObserving(StateAggregate aggregate, String serverId) {
        return CompletableFuture.completedFuture(null);
    }

    @Override
    public CompletableFuture<Boolean> hasOpenFence(StateAggregate aggregate) {
        return CompletableFuture.completedFuture(false);
    }

    @Override
    public CompletableFuture<Long> latestReleasedVersion(StateAggregate aggregate) {
        return CompletableFuture.completedFuture(0L);
    }

    @Override
    public void close() {
        handler = null;
    }

    private String serverId() {
        return "local";
    }
}

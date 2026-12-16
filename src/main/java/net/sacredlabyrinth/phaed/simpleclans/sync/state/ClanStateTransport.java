package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface ClanStateTransport extends AutoCloseable {

    void start(StateEventHandler handler);

    CompletableFuture<Set<InstanceLease>> requiredInstances(StateAggregate aggregate);

    CompletableFuture<Boolean> acquireWriteLock(StateAggregate aggregate, UUID token, Duration ttl);

    CompletableFuture<Void> renewWriteLock(StateAggregate aggregate, UUID token, Duration ttl);

    CompletableFuture<Void> releaseWriteLock(StateAggregate aggregate, UUID token);

    CompletableFuture<String> publish(StateEvent event);

    CompletableFuture<Void> acknowledge(UUID eventId, String serverId, long version);

    CompletableFuture<Set<String>> acknowledgements(UUID eventId);

    CompletableFuture<Void> publishLease(InstanceLease lease);

    CompletableFuture<Void> removeLease(String serverId);

    CompletableFuture<Void> observe(StateAggregate aggregate, String serverId);

    CompletableFuture<Void> stopObserving(StateAggregate aggregate, String serverId);

    CompletableFuture<Boolean> hasOpenFence(StateAggregate aggregate);

    CompletableFuture<Long> latestReleasedVersion(StateAggregate aggregate);

    @Override
    void close();
}

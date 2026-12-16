package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public final class InMemoryClanStateTransport implements ClanStateTransport {

    public static void resetAllHubs() {
        InMemoryClanStateHub.resetAll();
    }

    private final String groupId;
    private final String serverId;
    private final Duration defaultLeaseTtl;
    private final InMemoryClanStateHub hub;
    private final ExecutorService executor;
    private final AtomicBoolean started = new AtomicBoolean();
    private final ThreadLocal<Boolean> onExecutorThread = ThreadLocal.withInitial(() -> false);
    private volatile StateEventHandler handler;

    public InMemoryClanStateTransport(String groupId, String serverId) {
        this(groupId, serverId, Duration.ofSeconds(30));
    }

    public InMemoryClanStateTransport(String groupId, String serverId, Duration defaultLeaseTtl) {
        this.groupId = groupId;
        this.serverId = serverId;
        this.defaultLeaseTtl = defaultLeaseTtl;
        this.hub = InMemoryClanStateHub.forGroup(groupId);
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, "inmemory-state-" + serverId);
            thread.setDaemon(true);
            return thread;
        });
        hub.register(this);
    }

    @Override
    public void start(StateEventHandler handler) {
        this.handler = handler;
        started.set(true);
    }

    void deliver(StateEvent event) {
        if (!started.get() || handler == null) {
            return;
        }
        executor.execute(() -> {
            onExecutorThread.set(true);
            try {
                handler.onEvent(event);
            } finally {
                onExecutorThread.set(false);
            }
        });
    }

    @Override
    public CompletableFuture<Set<InstanceLease>> requiredInstances(StateAggregate aggregate) {
        return CompletableFuture.completedFuture(hub.requiredInstances(aggregate));
    }

    @Override
    public CompletableFuture<Boolean> acquireWriteLock(StateAggregate aggregate, UUID token, Duration ttl) {
        return CompletableFuture.completedFuture(hub.acquireWriteLock(aggregate, token, ttl));
    }

    @Override
    public CompletableFuture<Void> renewWriteLock(StateAggregate aggregate, UUID token, Duration ttl) {
        return CompletableFuture.supplyAsync(() -> {
            hub.renewWriteLock(aggregate, token, ttl);
            return null;
        }, executor);
    }

    @Override
    public CompletableFuture<Void> releaseWriteLock(StateAggregate aggregate, UUID token) {
        return CompletableFuture.supplyAsync(() -> {
            hub.releaseWriteLock(aggregate, token);
            return null;
        }, executor);
    }

    @Override
    public CompletableFuture<String> publish(StateEvent event) {
        return CompletableFuture.completedFuture(hub.publish(event));
    }

    @Override
    public CompletableFuture<Void> acknowledge(UUID eventId, String serverId, long version) {
        if (Boolean.TRUE.equals(onExecutorThread.get())) {
            hub.acknowledge(eventId, serverId, version);
            return CompletableFuture.completedFuture(null);
        }
        return CompletableFuture.supplyAsync(() -> {
            hub.acknowledge(eventId, serverId, version);
            return null;
        }, executor);
    }

    @Override
    public CompletableFuture<Set<String>> acknowledgements(UUID eventId) {
        return CompletableFuture.completedFuture(hub.acknowledgements(eventId));
    }

    @Override
    public CompletableFuture<Void> publishLease(InstanceLease lease) {
        return CompletableFuture.supplyAsync(() -> {
            hub.publishLease(lease, defaultLeaseTtl);
            return null;
        }, executor);
    }

    @Override
    public CompletableFuture<Void> removeLease(String serverId) {
        return CompletableFuture.supplyAsync(() -> {
            hub.removeLease(serverId);
            return null;
        }, executor);
    }

    @Override
    public CompletableFuture<Void> observe(StateAggregate aggregate, String serverId) {
        return CompletableFuture.supplyAsync(() -> {
            hub.observe(aggregate, serverId);
            return null;
        }, executor);
    }

    @Override
    public CompletableFuture<Void> stopObserving(StateAggregate aggregate, String serverId) {
        return CompletableFuture.supplyAsync(() -> {
            hub.stopObserving(aggregate, serverId);
            return null;
        }, executor);
    }

    @Override
    public CompletableFuture<Boolean> hasOpenFence(StateAggregate aggregate) {
        return CompletableFuture.completedFuture(hub.hasOpenFence(aggregate));
    }

    @Override
    public CompletableFuture<Long> latestReleasedVersion(StateAggregate aggregate) {
        return CompletableFuture.completedFuture(hub.latestReleasedVersion(aggregate));
    }

  InMemoryClanStateHub hubForTests() {
        return hub;
    }

    String getServerId() {
        return serverId;
    }

    String getGroupId() {
        return groupId;
    }

    @Override
    public void close() {
        started.set(false);
        hub.unregister(this);
        executor.shutdownNow();
    }
}

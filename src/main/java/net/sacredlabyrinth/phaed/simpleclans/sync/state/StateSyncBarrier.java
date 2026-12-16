package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEventType;

import java.time.Duration;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public final class StateSyncBarrier {

    private final ClanStateTransport transport;
    private final String groupId;
    private final ExecutorService executor;
    private final Duration ackTimeout;
    private final Duration pollInterval;

    public StateSyncBarrier(ClanStateTransport transport, String groupId) {
        this(transport, groupId, Duration.ofSeconds(5), Duration.ofMillis(25));
    }

    public StateSyncBarrier(ClanStateTransport transport, String groupId, Duration ackTimeout, Duration pollInterval) {
        this.transport = transport;
        this.groupId = groupId;
        this.ackTimeout = ackTimeout;
        this.pollInterval = pollInterval;
        this.executor = Executors.newCachedThreadPool(r -> {
            Thread thread = new Thread(r, "state-sync-barrier");
            thread.setDaemon(true);
            return thread;
        });
    }

    public CompletableFuture<BarrierResult> execute(
            String groupId,
            StateAggregate aggregate,
            UUID lockToken,
            Duration lockTtl,
            long expectedVersion,
            StateBarrierMutation mutation) {
        return CompletableFuture.supplyAsync(
                () -> runBarrier(groupId, aggregate, lockToken, lockTtl, expectedVersion, mutation), executor);
    }

    private BarrierResult runBarrier(
            String groupId,
            StateAggregate aggregate,
            UUID lockToken,
            Duration lockTtl,
            long expectedVersion,
            StateBarrierMutation mutation) {
        UUID fenceEventId = UUID.randomUUID();
        UUID snapshotEventId = null;
        boolean lockHeld = false;
        try {
            Boolean acquired = transport.acquireWriteLock(aggregate, lockToken, lockTtl).join();
            if (!Boolean.TRUE.equals(acquired)) {
                return BarrierResult.rejected("write lock unavailable");
            }
            lockHeld = true;

            Set<InstanceLease> required = transport.requiredInstances(aggregate).join();
            long fenceVersion = expectedVersion + 1L;
            StateEvent fenceEvent = new StateEvent(
                    fenceEventId,
                    groupId,
                    aggregate,
                    fenceVersion,
                    StateEventType.FENCE,
                    "",
                    System.currentTimeMillis());
            transport.publish(fenceEvent).join();

            if (!waitForAcks(fenceEventId, requiredServerIds(required))) {
                return BarrierResult.rejected("fence acknowledgement timeout");
            }

            StateEvent snapshotEvent;
            try {
                snapshotEvent = mutation.mutate();
            } catch (Exception ex) {
                return BarrierResult.rejected(ex.getMessage());
            }
            if (snapshotEvent == null) {
                return BarrierResult.rejected("mutation returned null snapshot");
            }
            snapshotEventId = snapshotEvent.getEventId();
            transport.publish(snapshotEvent).join();

            if (!waitForAcks(snapshotEventId, requiredServerIds(required))) {
                return BarrierResult.committedNotConverged(
                        fenceEventId,
                        snapshotEventId,
                        "snapshot acknowledgement timeout");
            }

            StateEvent releaseEvent = new StateEvent(
                    UUID.randomUUID(),
                    groupId,
                    aggregate,
                    snapshotEvent.getStateVersion(),
                    StateEventType.RELEASE,
                    "",
                    System.currentTimeMillis());
            transport.publish(releaseEvent).join();
            transport.releaseWriteLock(aggregate, lockToken).join();
            lockHeld = false;
            return BarrierResult.applied(fenceEventId, snapshotEventId);
        } catch (Exception ex) {
            if (snapshotEventId != null) {
                return BarrierResult.committedNotConverged(fenceEventId, snapshotEventId, ex.getMessage());
            }
            return BarrierResult.unavailable(ex.getMessage());
        } finally {
            if (lockHeld) {
                try {
                    transport.releaseWriteLock(aggregate, lockToken).join();
                } catch (Exception ignored) {
                    // best effort
                }
            }
        }
    }

    private boolean waitForAcks(UUID eventId, Set<String> requiredServers) throws InterruptedException {
        long deadline = System.currentTimeMillis() + ackTimeout.toMillis();
        while (System.currentTimeMillis() < deadline) {
            Set<String> acks = transport.acknowledgements(eventId).join();
            if (acks.containsAll(requiredServers)) {
                return true;
            }
            TimeUnit.MILLISECONDS.sleep(pollInterval.toMillis());
        }
        return false;
    }

    private Set<String> requiredServerIds(Set<InstanceLease> required) {
        Set<String> serverIds = new HashSet<>();
        for (InstanceLease lease : required) {
            serverIds.add(lease.getServerId());
        }
        return serverIds;
    }

    public void close() {
        executor.shutdownNow();
    }
}

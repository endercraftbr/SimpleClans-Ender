package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEventType;
import net.sacredlabyrinth.phaed.simpleclans.state.StateMutationStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StateSyncBarrierTest {

    private static final String GROUP = "survival";

    @BeforeEach
    @AfterEach
    void reset() {
        InMemoryClanStateTransport.resetAllHubs();
    }

    @Test
    void successfulBarrierAppliesMutationAndReleasesLock() throws Exception {
        TestCluster cluster = TestCluster.of("srv-1", "srv-2");
        StateAggregate aggregate = StateAggregate.clan(1L);
        UUID lockToken = UUID.randomUUID();
        StateSyncBarrier barrier = new StateSyncBarrier(cluster.coordinator(), GROUP, Duration.ofSeconds(2), Duration.ofMillis(10));

        BarrierResult result = barrier.execute(
                GROUP,
                aggregate,
                lockToken,
                Duration.ofSeconds(5),
                4L,
                () -> snapshotEvent(aggregate, 5L)).get(3, TimeUnit.SECONDS);

        assertTrue(result.isSuccess());
        assertEquals(StateMutationStatus.APPLIED, result.getStatus());
        assertTrue(cluster.coordinator().acquireWriteLock(aggregate, UUID.randomUUID(), Duration.ofSeconds(1)).get());
        cluster.close();
        barrier.close();
    }

    @Test
    void preCommitFailureDoesNotInvokeMutation() throws Exception {
        TestCluster cluster = TestCluster.of("srv-1", "srv-2");
        cluster.stopAcknowledging("srv-2");
        StateAggregate aggregate = StateAggregate.clan(1L);
        StateSyncBarrier barrier = new StateSyncBarrier(cluster.coordinator(), GROUP, Duration.ofMillis(200), Duration.ofMillis(10));

        BarrierResult result = barrier.execute(
                GROUP,
                aggregate,
                UUID.randomUUID(),
                Duration.ofSeconds(2),
                1L,
                () -> {
                    throw new AssertionError("mutation should not run");
                }).get(2, TimeUnit.SECONDS);

        assertFalse(result.isSuccess());
        assertEquals(StateMutationStatus.REJECTED, result.getStatus());
        cluster.close();
        barrier.close();
    }

    @Test
    void postCommitFailureReturnsCommittedNotConverged() throws Exception {
        TestCluster cluster = TestCluster.of("srv-1", "srv-2");
        cluster.ackOnlyFences("srv-2");
        StateAggregate aggregate = StateAggregate.clan(1L);
        StateSyncBarrier barrier = new StateSyncBarrier(cluster.coordinator(), GROUP, Duration.ofMillis(300), Duration.ofMillis(10));

        BarrierResult result = barrier.execute(
                GROUP,
                aggregate,
                UUID.randomUUID(),
                Duration.ofSeconds(2),
                2L,
                () -> snapshotEvent(aggregate, 3L)).get(3, TimeUnit.SECONDS);

        assertFalse(result.isSuccess());
        assertEquals(StateMutationStatus.COMMITTED_NOT_CONVERGED, result.getStatus());
        cluster.close();
        barrier.close();
    }

    @Test
    void unrelatedObserverIsExcludedFromBarrier() throws Exception {
        TestCluster cluster = TestCluster.of("srv-1", "srv-2");
        InMemoryClanStateTransport observer = new InMemoryClanStateTransport(GROUP, "events-1");
        observer.publishLease(lease("events-1", StateInstanceRole.EVENT_OBSERVER)).get();
        observer.observe(StateAggregate.clan(50L), "events-1").get();
        autoAck(observer);

        StateAggregate aggregate = StateAggregate.clan(1L);
        StateSyncBarrier barrier = new StateSyncBarrier(cluster.coordinator(), GROUP, Duration.ofSeconds(2), Duration.ofMillis(10));

        BarrierResult result = barrier.execute(
                GROUP,
                aggregate,
                UUID.randomUUID(),
                Duration.ofSeconds(2),
                0L,
                () -> snapshotEvent(aggregate, 1L)).get(3, TimeUnit.SECONDS);

        assertTrue(result.isSuccess());
        observer.close();
        cluster.close();
        barrier.close();
    }

    @Test
    void materializedObserverMustAcknowledge() throws Exception {
        TestCluster cluster = TestCluster.of("srv-1");
        InMemoryClanStateTransport observer = new InMemoryClanStateTransport(GROUP, "events-1");
        observer.publishLease(lease("events-1", StateInstanceRole.EVENT_OBSERVER)).get();
        StateAggregate aggregate = StateAggregate.clan(1L);
        observer.observe(aggregate, "events-1").get();
        autoAck(observer);

        StateSyncBarrier barrier = new StateSyncBarrier(cluster.coordinator(), GROUP, Duration.ofSeconds(2), Duration.ofMillis(10));
        BarrierResult result = barrier.execute(
                GROUP,
                aggregate,
                UUID.randomUUID(),
                Duration.ofSeconds(2),
                1L,
                () -> snapshotEvent(aggregate, 2L)).get(3, TimeUnit.SECONDS);

        assertTrue(result.isSuccess());
        observer.close();
        cluster.close();
        barrier.close();
    }

    @Test
    void expiredLeaseDoesNotBlockBarrier() throws Exception {
        InMemoryClanStateTransport fastExpiry = new InMemoryClanStateTransport(GROUP, "srv-2", Duration.ofMillis(40));
        TestCluster cluster = TestCluster.of("srv-1");
        fastExpiry.publishLease(lease("srv-2", StateInstanceRole.FULL)).get();
        autoAck(fastExpiry);
        Thread.sleep(60L);

        StateAggregate aggregate = StateAggregate.clan(1L);
        StateSyncBarrier barrier = new StateSyncBarrier(cluster.coordinator(), GROUP, Duration.ofSeconds(2), Duration.ofMillis(10));
        BarrierResult result = barrier.execute(
                GROUP,
                aggregate,
                UUID.randomUUID(),
                Duration.ofSeconds(2),
                0L,
                () -> snapshotEvent(aggregate, 1L)).get(3, TimeUnit.SECONDS);

        assertTrue(result.isSuccess());
        fastExpiry.close();
        cluster.close();
        barrier.close();
    }

    private static StateEvent snapshotEvent(StateAggregate aggregate, long version) {
        return new StateEvent(
                UUID.randomUUID(),
                GROUP,
                aggregate,
                version,
                StateEventType.SNAPSHOT,
                "{\"tag\":\"ABC\"}",
                System.currentTimeMillis());
    }

    private static InstanceLease lease(String serverId, StateInstanceRole role) {
        return new InstanceLease(serverId, GROUP, role, "build-1", StateEvent.SCHEMA_VERSION, "ACTIVE",
                System.currentTimeMillis());
    }

    private static void autoAck(InMemoryClanStateTransport transport) {
        transport.start(event -> transport.acknowledge(
                event.getEventId(),
                transport.getServerId(),
                event.getStateVersion()));
    }

    private static final class TestCluster {
        private InMemoryClanStateTransport coordinator;
        private final java.util.List<InMemoryClanStateTransport> members = new java.util.ArrayList<>();

        private TestCluster(InMemoryClanStateTransport coordinator) {
            this.coordinator = coordinator;
        }

        static TestCluster of(String... serverIds) throws Exception {
            InMemoryClanStateTransport coordinator = null;
            TestCluster cluster = new TestCluster(null);
            for (String serverId : serverIds) {
                InMemoryClanStateTransport transport = new InMemoryClanStateTransport(GROUP, serverId);
                transport.publishLease(lease(serverId, StateInstanceRole.FULL)).get();
                autoAck(transport);
                cluster.members.add(transport);
                if (coordinator == null) {
                    coordinator = transport;
                }
            }
            cluster.coordinator = coordinator;
            return cluster;
        }

        InMemoryClanStateTransport coordinator() {
            return coordinator;
        }

        void stopAcknowledging(String serverId) {
            for (InMemoryClanStateTransport transport : members) {
                if (transport.getServerId().equals(serverId)) {
                    transport.start(event -> {
                    });
                }
            }
        }

        void ackOnlyFences(String serverId) {
            for (InMemoryClanStateTransport transport : members) {
                if (transport.getServerId().equals(serverId)) {
                    transport.start(event -> {
                        if (event.getType() == StateEventType.FENCE) {
                            transport.acknowledge(event.getEventId(), serverId, event.getStateVersion());
                        }
                    });
                }
            }
        }

        void close() {
            for (InMemoryClanStateTransport transport : members) {
                transport.close();
            }
        }
    }
}

package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEventType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StateEventConsumerTest {

    private static final String GROUP = "survival";
    private static final String SERVER = "srv-1";

    @BeforeEach
    @AfterEach
    void reset() {
        InMemoryClanStateTransport.resetAllHubs();
    }

    @Test
    void fenceMarksAggregateUnreadableAndAcks() throws Exception {
        InMemoryClanStateTransport transport = new InMemoryClanStateTransport(GROUP, SERVER);
        ClanStateReadinessGate gate = new ClanStateReadinessGate();
        List<StateEvent> applied = new ArrayList<>();
        StateEventConsumer consumer = consumer(transport, gate, applied);
        consumer.start();

        StateAggregate aggregate = StateAggregate.clan(1L);
        StateEvent fence = event(aggregate, StateEventType.FENCE, 2L);
        transport.publish(fence).get(1, TimeUnit.SECONDS);

        await(() -> gate.status(aggregate) == ClanStateReadinessGate.ReadinessStatus.FENCED);
        assertFalse(gate.requireReadable(aggregate));
        await(() -> transport.acknowledgements(fence.getEventId()).get().contains(SERVER));
        transport.close();
    }

    @Test
    void snapshotAppliesOnceAndAdvancesVersion() throws Exception {
        InMemoryClanStateTransport transport = new InMemoryClanStateTransport(GROUP, SERVER);
        ClanStateReadinessGate gate = new ClanStateReadinessGate();
        List<StateEvent> applied = new ArrayList<>();
        StateEventConsumer consumer = consumer(transport, gate, applied);
        consumer.start();

        StateAggregate aggregate = StateAggregate.clan(1L);
        transport.publish(event(aggregate, StateEventType.FENCE, 2L)).get();
        await(() -> gate.status(aggregate) == ClanStateReadinessGate.ReadinessStatus.FENCED);

        StateEvent snapshot = event(aggregate, StateEventType.SNAPSHOT, 2L);
        transport.publish(snapshot).get();
        transport.publish(snapshot).get();

        await(() -> applied.size() == 1);
        assertEquals(2L, gate.appliedVersion(aggregate));
        transport.close();
    }

    @Test
    void releaseOnlyAcksWhenAppliedVersionIsSufficient() throws Exception {
        InMemoryClanStateTransport transport = new InMemoryClanStateTransport(GROUP, SERVER);
        ClanStateReadinessGate gate = new ClanStateReadinessGate();
        List<StateEvent> applied = new ArrayList<>();
        StateEventConsumer consumer = consumer(transport, gate, applied);
        consumer.start();

        StateAggregate aggregate = StateAggregate.clan(1L);
        gate.markReady(aggregate, 0L);
        StateEvent release = event(aggregate, StateEventType.RELEASE, 2L);
        transport.publish(release).get();
        Thread.sleep(100L);
        assertTrue(transport.acknowledgements(release.getEventId()).get().isEmpty());

        gate.onSnapshotApplied(aggregate, 2L);
        StateEvent secondRelease = event(aggregate, StateEventType.RELEASE, 2L);
        transport.publish(secondRelease).get();
        await(() -> transport.acknowledgements(secondRelease.getEventId()).get().contains(SERVER));
        assertTrue(gate.requireReadable(aggregate));
        transport.close();
    }

    @Test
    void versionGapTriggersRecoveryLoader() throws Exception {
        InMemoryClanStateTransport transport = new InMemoryClanStateTransport(GROUP, SERVER);
        ClanStateReadinessGate gate = new ClanStateReadinessGate();
        List<StateEvent> applied = new ArrayList<>();
        StateEventConsumer consumer = new StateEventConsumer(
                GROUP,
                SERVER,
                transport,
                gate,
                applied::add,
                Executors.newSingleThreadExecutor(),
                aggregate -> CompletableFuture.completedFuture(2L));
        consumer.start();

        StateAggregate aggregate = StateAggregate.clan(1L);
        transport.publish(event(aggregate, StateEventType.SNAPSHOT, 3L)).get();

        await(() -> applied.size() == 1);
        assertEquals(3L, gate.appliedVersion(aggregate));
        transport.close();
    }

    private static StateEventConsumer consumer(
            InMemoryClanStateTransport transport,
            ClanStateReadinessGate gate,
            List<StateEvent> applied) {
        return new StateEventConsumer(
                GROUP,
                SERVER,
                transport,
                gate,
                applied::add,
                Executors.newSingleThreadExecutor(),
                aggregate -> CompletableFuture.completedFuture(0L));
    }

    private static StateEvent event(StateAggregate aggregate, StateEventType type, long version) {
        return new StateEvent(
                UUID.randomUUID(),
                GROUP,
                aggregate,
                version,
                type,
                "{}",
                System.currentTimeMillis());
    }

    private static void await(java.util.concurrent.Callable<Boolean> condition) throws Exception {
        long deadline = System.currentTimeMillis() + 2_000L;
        while (System.currentTimeMillis() < deadline) {
            if (condition.call()) {
                return;
            }
            Thread.sleep(20L);
        }
        throw new AssertionError("condition not met before timeout");
    }
}

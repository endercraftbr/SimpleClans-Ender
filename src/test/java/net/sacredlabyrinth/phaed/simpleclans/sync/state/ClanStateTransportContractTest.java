package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEventType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClanStateTransportContractTest {

    private static final String GROUP = "survival";

    @BeforeEach
    @AfterEach
    void resetHubs() {
        InMemoryClanStateTransport.resetAllHubs();
    }

    @Test
    void groupsAreIsolated() throws Exception {
        InMemoryClanStateTransport groupA = new InMemoryClanStateTransport("group-a", "a-1");
        InMemoryClanStateTransport groupB = new InMemoryClanStateTransport("group-b", "b-1");
        List<StateEvent> receivedA = new CopyOnWriteArrayList<>();
        List<StateEvent> receivedB = new CopyOnWriteArrayList<>();
        groupA.start(receivedA::add);
        groupB.start(receivedB::add);

        StateAggregate aggregate = StateAggregate.clan(1L);
        StateEvent event = event("group-a", aggregate, StateEventType.SNAPSHOT, 1L);
        groupA.publish(event).get(1, TimeUnit.SECONDS);

        await(() -> receivedA.size() == 1);
        assertEquals(0, receivedB.size());
        groupA.close();
        groupB.close();
    }

    @Test
    void writeLockRequiresMatchingToken() throws Exception {
        InMemoryClanStateTransport transport = new InMemoryClanStateTransport(GROUP, "srv-1");
        StateAggregate aggregate = StateAggregate.clan(10L);
        UUID owner = UUID.randomUUID();
        UUID intruder = UUID.randomUUID();

        assertTrue(transport.acquireWriteLock(aggregate, owner, Duration.ofSeconds(2)).get());
        assertFalse(transport.acquireWriteLock(aggregate, intruder, Duration.ofSeconds(2)).get());

        transport.releaseWriteLock(aggregate, intruder).get();
        assertFalse(transport.acquireWriteLock(aggregate, intruder, Duration.ofSeconds(2)).get());
        transport.releaseWriteLock(aggregate, owner).get();
        assertTrue(transport.acquireWriteLock(aggregate, intruder, Duration.ofSeconds(2)).get());

        transport.close();
    }

    @Test
    void expiredLeaseIsExcludedFromRequiredInstances() throws Exception {
        InMemoryClanStateTransport transport = new InMemoryClanStateTransport(GROUP, "srv-1", Duration.ofMillis(50));
        InstanceLease lease = lease("srv-1", StateInstanceRole.FULL);
        transport.publishLease(lease).get();
        StateAggregate aggregate = StateAggregate.clan(1L);

        Set<InstanceLease> active = transport.requiredInstances(aggregate).get();
        assertEquals(1, active.size());

        Thread.sleep(80L);
        Set<InstanceLease> expired = transport.requiredInstances(aggregate).get();
        assertTrue(expired.isEmpty());
        transport.close();
    }

    @Test
    void publishFansOutToAllStartedInstances() throws Exception {
        InMemoryClanStateTransport one = new InMemoryClanStateTransport(GROUP, "srv-1");
        InMemoryClanStateTransport two = new InMemoryClanStateTransport(GROUP, "srv-2");
        List<StateEvent> first = new CopyOnWriteArrayList<>();
        List<StateEvent> second = new CopyOnWriteArrayList<>();
        one.start(first::add);
        two.start(second::add);

        StateAggregate aggregate = StateAggregate.clan(5L);
        one.publish(event(GROUP, aggregate, StateEventType.FENCE, 2L)).get();

        await(() -> first.size() == 1 && second.size() == 1);
        assertEquals(StateEventType.FENCE, first.get(0).getType());
        assertEquals(StateEventType.FENCE, second.get(0).getType());
        one.close();
        two.close();
    }

    @Test
    void acknowledgementsAreIdempotent() throws Exception {
        InMemoryClanStateTransport transport = new InMemoryClanStateTransport(GROUP, "srv-1");
        UUID eventId = UUID.randomUUID();
        transport.acknowledge(eventId, "srv-1", 3L).get();
        transport.acknowledge(eventId, "srv-1", 3L).get();
        transport.acknowledge(eventId, "srv-2", 3L).get();

        Set<String> acks = transport.acknowledgements(eventId).get();
        assertEquals(Set.of("srv-1", "srv-2"), acks);
        transport.close();
    }

    @Test
    void eventsPreservePublicationOrder() throws Exception {
        InMemoryClanStateTransport transport = new InMemoryClanStateTransport(GROUP, "srv-1");
        List<StateEvent> received = new CopyOnWriteArrayList<>();
        transport.start(received::add);
        StateAggregate aggregate = StateAggregate.clan(7L);

        transport.publish(event(GROUP, aggregate, StateEventType.FENCE, 1L)).get();
        transport.publish(event(GROUP, aggregate, StateEventType.SNAPSHOT, 2L)).get();
        transport.publish(event(GROUP, aggregate, StateEventType.RELEASE, 2L)).get();

        await(() -> received.size() == 3);
        assertEquals(StateEventType.FENCE, received.get(0).getType());
        assertEquals(StateEventType.SNAPSHOT, received.get(1).getType());
        assertEquals(StateEventType.RELEASE, received.get(2).getType());
        transport.close();
    }

    @Test
    void observerOnlyIncludedWhenRegisteredForAggregate() throws Exception {
        InMemoryClanStateTransport full = new InMemoryClanStateTransport(GROUP, "full-1");
        InMemoryClanStateTransport observer = new InMemoryClanStateTransport(GROUP, "events-1");
        full.publishLease(lease("full-1", StateInstanceRole.FULL)).get();
        observer.publishLease(lease("events-1", StateInstanceRole.EVENT_OBSERVER)).get();

        StateAggregate watched = StateAggregate.clan(99L);
        StateAggregate other = StateAggregate.clan(100L);
        observer.observe(watched, "events-1").get();

        Set<InstanceLease> requiredForWatched = full.requiredInstances(watched).get();
        Set<InstanceLease> requiredForOther = full.requiredInstances(other).get();

        assertEquals(2, requiredForWatched.size());
        assertEquals(1, requiredForOther.size());
        full.close();
        observer.close();
    }

    private static StateEvent event(String groupId, StateAggregate aggregate, StateEventType type, long version) {
        return new StateEvent(
                UUID.randomUUID(),
                groupId,
                aggregate,
                version,
                type,
                "{}",
                System.currentTimeMillis());
    }

    private static InstanceLease lease(String serverId, StateInstanceRole role) {
        return new InstanceLease(serverId, GROUP, role, "build-1", StateEvent.SCHEMA_VERSION, "ACTIVE",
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

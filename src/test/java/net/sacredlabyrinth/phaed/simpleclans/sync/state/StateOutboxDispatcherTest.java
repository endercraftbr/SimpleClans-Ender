package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.OutboxRecord;
import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregateType;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEventType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StateOutboxDispatcherTest {

    private static final String GROUP = "survival";

    @BeforeEach
    @AfterEach
    void reset() {
        InMemoryClanStateTransport.resetAllHubs();
    }

    @Test
    void publishesUnpublishedRecordsInOrder() throws Exception {
        InMemoryClanStateTransport transport = new InMemoryClanStateTransport(GROUP, "srv-1");
        RecordingOutboxSource source = new RecordingOutboxSource(
                record(1L, StateEventType.FENCE),
                record(2L, StateEventType.SNAPSHOT),
                record(2L, StateEventType.RELEASE));
        StateOutboxDispatcher dispatcher = new StateOutboxDispatcher(source, transport, 10, 1_000L);

        dispatcher.pollOnce();

        assertEquals(3, source.published.size());
        assertEquals("1", source.published.get(0).streamId);
        assertEquals("2", source.published.get(1).streamId);
        assertEquals("3", source.published.get(2).streamId);
        assertTrue(transport.hubForTests().events().size() >= 3);
        transport.close();
        dispatcher.close();
    }

    @Test
    void duplicatePublishUsesStableEventId() throws Exception {
        InMemoryClanStateTransport transport = new InMemoryClanStateTransport(GROUP, "srv-1");
        OutboxRecord record = record(5L, StateEventType.SNAPSHOT);
        RecordingOutboxSource source = new RecordingOutboxSource(record);
        StateOutboxDispatcher dispatcher = new StateOutboxDispatcher(source, transport, 10, 1_000L);

        dispatcher.pollOnce();
        dispatcher.pollOnce();

        assertEquals(1, source.published.size());
        assertEquals(1, transport.hubForTests().events().size());
        assertEquals(record.getEventId(), transport.hubForTests().events().get(0).getEvent().getEventId());
        transport.close();
        dispatcher.close();
    }

    @Test
    void publishFailureIsRecorded() throws Exception {
        FailingTransport transport = new FailingTransport();
        RecordingOutboxSource source = new RecordingOutboxSource(record(1L, StateEventType.SNAPSHOT));
        StateOutboxDispatcher dispatcher = new StateOutboxDispatcher(source, transport, 10, 1_000L);

        try {
            dispatcher.pollOnce();
        } catch (Exception ignored) {
            // expected from publishRecord
        }

        assertEquals(1, source.failures.size());
        dispatcher.close();
    }

    private static OutboxRecord record(long version, StateEventType type) {
        return new OutboxRecord(
                UUID.randomUUID(),
                GROUP,
                StateAggregateType.CLAN,
                "42",
                version,
                type,
                StateEvent.SCHEMA_VERSION,
                "{}",
                System.currentTimeMillis(),
                null,
                null,
                0,
                null);
    }

    private static final class RecordingOutboxSource implements OutboxSource {
        private final List<OutboxRecord> pending;
        private final List<Published> published = new CopyOnWriteArrayList<>();
        private final List<UUID> failures = new CopyOnWriteArrayList<>();

        RecordingOutboxSource(OutboxRecord... records) {
            pending = new ArrayList<>(List.of(records));
        }

        @Override
        public List<OutboxRecord> findUnpublished(int limit) {
            if (pending.isEmpty()) {
                return List.of();
            }
            int count = Math.min(limit, pending.size());
            List<OutboxRecord> batch = new ArrayList<>(pending.subList(0, count));
            pending.subList(0, count).clear();
            return batch;
        }

        @Override
        public void markPublished(UUID eventId, String streamId) {
            published.add(new Published(eventId, streamId));
        }

        @Override
        public void markPublishFailure(UUID eventId, String error) {
            failures.add(eventId);
        }
    }

    private static final class Published {
        private final UUID eventId;
        final String streamId;

        Published(UUID eventId, String streamId) {
            this.eventId = eventId;
            this.streamId = streamId;
        }
    }

    private static final class FailingTransport implements ClanStateTransport {
        private final InMemoryClanStateTransport delegate = new InMemoryClanStateTransport(GROUP, "srv-fail");

        @Override
        public void start(StateEventHandler handler) {
            delegate.start(handler);
        }

        @Override
        public CompletableFuture<Set<InstanceLease>> requiredInstances(StateAggregate aggregate) {
            return delegate.requiredInstances(aggregate);
        }

        @Override
        public CompletableFuture<Boolean> acquireWriteLock(StateAggregate aggregate, UUID token, Duration ttl) {
            return delegate.acquireWriteLock(aggregate, token, ttl);
        }

        @Override
        public CompletableFuture<Void> renewWriteLock(StateAggregate aggregate, UUID token, Duration ttl) {
            return delegate.renewWriteLock(aggregate, token, ttl);
        }

        @Override
        public CompletableFuture<Void> releaseWriteLock(StateAggregate aggregate, UUID token) {
            return delegate.releaseWriteLock(aggregate, token);
        }

        @Override
        public CompletableFuture<String> publish(net.sacredlabyrinth.phaed.simpleclans.state.StateEvent event) {
            return CompletableFuture.failedFuture(new IllegalStateException("redis down"));
        }

        @Override
        public CompletableFuture<Void> acknowledge(UUID eventId, String serverId, long version) {
            return delegate.acknowledge(eventId, serverId, version);
        }

        @Override
        public CompletableFuture<Set<String>> acknowledgements(UUID eventId) {
            return delegate.acknowledgements(eventId);
        }

        @Override
        public CompletableFuture<Void> publishLease(InstanceLease lease) {
            return delegate.publishLease(lease);
        }

        @Override
        public CompletableFuture<Void> removeLease(String serverId) {
            return delegate.removeLease(serverId);
        }

        @Override
        public CompletableFuture<Void> observe(StateAggregate aggregate, String serverId) {
            return delegate.observe(aggregate, serverId);
        }

        @Override
        public CompletableFuture<Void> stopObserving(StateAggregate aggregate, String serverId) {
            return delegate.stopObserving(aggregate, serverId);
        }

        @Override
        public CompletableFuture<Boolean> hasOpenFence(StateAggregate aggregate) {
            return delegate.hasOpenFence(aggregate);
        }

        @Override
        public CompletableFuture<Long> latestReleasedVersion(StateAggregate aggregate) {
            return delegate.latestReleasedVersion(aggregate);
        }

        @Override
        public void close() {
            delegate.close();
        }
    }
}

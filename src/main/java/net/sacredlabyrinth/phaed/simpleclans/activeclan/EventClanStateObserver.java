package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregateType;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEventType;
import net.sacredlabyrinth.phaed.simpleclans.sync.state.ClanStateTransport;
import net.sacredlabyrinth.phaed.simpleclans.sync.state.InstanceLease;
import net.sacredlabyrinth.phaed.simpleclans.sync.state.StateEventConsumer;
import net.sacredlabyrinth.phaed.simpleclans.sync.state.StateInstanceRole;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

public final class EventClanStateObserver implements AutoCloseable {

    private final String groupId;
    private final String serverId;
    private final ClanStateTransport transport;
    private final ConsistentRemoteClanSnapshotLoader loader;
    private final ActiveClanMirrorRegistry mirrors;
    private final Executor mainThread;
    private final StateEventConsumer consumer;
    private final Map<ObservationKey, AtomicInteger> refCounts = new ConcurrentHashMap<>();
    private final Map<Long, Long> readableVersions = new ConcurrentHashMap<>();
    private final Map<Long, Long> fencedVersions = new ConcurrentHashMap<>();

    public EventClanStateObserver(
            @NotNull String groupId,
            @NotNull String serverId,
            @NotNull String buildFingerprint,
            int schemaVersion,
            @NotNull ClanStateTransport transport,
            @NotNull RemoteClanSnapshotSource snapshotSource,
            @NotNull ActiveClanMirrorRegistry mirrors,
            @NotNull Executor mainThread) {
        this.groupId = Objects.requireNonNull(groupId, "groupId");
        this.serverId = Objects.requireNonNull(serverId, "serverId");
        this.transport = Objects.requireNonNull(transport, "transport");
        this.mirrors = Objects.requireNonNull(mirrors, "mirrors");
        this.mainThread = Objects.requireNonNull(mainThread, "mainThread");
        this.loader = new ConsistentRemoteClanSnapshotLoader(snapshotSource, transport);
        this.consumer = new StateEventConsumer(
                groupId,
                serverId,
                transport,
                new net.sacredlabyrinth.phaed.simpleclans.sync.state.ClanStateReadinessGate(),
                this::handleObservedEvent,
                mainThread,
                aggregate -> CompletableFuture.completedFuture(readableVersions.getOrDefault(aggregate.getClanId(), 0L)));
    }

    public void start() throws Exception {
        InstanceLease lease = new InstanceLease(
                serverId,
                groupId,
                StateInstanceRole.EVENT_OBSERVER,
                "events",
                StateEvent.SCHEMA_VERSION,
                "ACTIVE",
                System.currentTimeMillis());
        transport.publishLease(lease).get();
        consumer.start();
    }

    public CompletionStage<ClanStateSnapshot> observeAndLoad(
            @NotNull String groupId,
            long clanId,
            @NotNull UUID localConsumer) {
        if (!this.groupId.equals(groupId)) {
            return CompletableFuture.completedFuture(null);
        }
        ObservationKey key = new ObservationKey(clanId, localConsumer);
        int refs = refCounts.computeIfAbsent(key, ignored -> new AtomicInteger()).incrementAndGet();
        if (refs == 1) {
            transport.observe(StateAggregate.clan(groupId, clanId), serverId);
        }
        return loader.loadConsistent(groupId, clanId).thenApply(snapshot -> {
            if (snapshot == null) {
                return null;
            }
            CompletableFuture<Void> applied = new CompletableFuture<>();
            mainThread.execute(() -> {
                try {
                    mirrors.replaceSnapshot(groupId, snapshot);
                    readableVersions.put(clanId, snapshot.getStateVersion());
                    fencedVersions.remove(clanId);
                } finally {
                    applied.complete(null);
                }
            });
            applied.join();
            return snapshot;
        });
    }

    public void release(@NotNull String groupId, long clanId, @NotNull UUID localConsumer) {
        if (!this.groupId.equals(groupId)) {
            return;
        }
        ObservationKey key = new ObservationKey(clanId, localConsumer);
        AtomicInteger counter = refCounts.get(key);
        if (counter == null) {
            return;
        }
        int remaining = counter.decrementAndGet();
        if (remaining <= 0) {
            refCounts.remove(key);
            transport.stopObserving(StateAggregate.clan(groupId, clanId), serverId);
        }
    }

    public boolean isReadable(@NotNull String groupId, long clanId) {
        if (!this.groupId.equals(groupId)) {
            return false;
        }
        return !fencedVersions.containsKey(clanId);
    }

    public void onStateEvent(@NotNull StateEvent event) {
        handleObservedEvent(event);
    }

    @Override
    public void close() {
        consumer.close();
        transport.close();
    }

    private void handleObservedEvent(StateEvent event) {
        if (!groupId.equals(event.getGroupId())) {
            return;
        }
        if (event.getAggregate().getType() != StateAggregateType.CLAN) {
            return;
        }
        long clanId = event.getAggregate().getClanId();
        if (!isMaterialized(clanId)) {
            return;
        }
        switch (event.getType()) {
            case FENCE:
                fencedVersions.put(clanId, event.getStateVersion());
                mirrors.markUnreadable(groupId, clanId, event.getStateVersion());
                break;
            case SNAPSHOT:
                ClanStateSnapshot snapshot = ClanStateSnapshot.fromJson(event.getPayloadJson());
                mainThread.execute(() -> mirrors.replaceSnapshot(groupId, snapshot));
                readableVersions.put(clanId, event.getStateVersion());
                break;
            case RELEASE:
                if (readableVersions.getOrDefault(clanId, 0L) >= event.getStateVersion()) {
                    fencedVersions.remove(clanId);
                    mirrors.markReadable(groupId, clanId, event.getStateVersion());
                }
                break;
            case DELETE:
                fencedVersions.remove(clanId);
                readableVersions.remove(clanId);
                mainThread.execute(() -> mirrors.markUnreadable(groupId, clanId, event.getStateVersion()));
                break;
            default:
                break;
        }
    }

    private boolean isMaterialized(long clanId) {
        for (ObservationKey key : refCounts.keySet()) {
            if (key.clanId == clanId && refCounts.get(key).get() > 0) {
                return true;
            }
        }
        return mirrors.findObservedClan(groupId, clanId).isPresent();
    }

    private static final class ObservationKey {
        private final long clanId;
        private final UUID consumer;

        private ObservationKey(long clanId, UUID consumer) {
            this.clanId = clanId;
            this.consumer = consumer;
        }

        @Override
        public boolean equals(Object other) {
            if (this == other) {
                return true;
            }
            if (!(other instanceof ObservationKey)) {
                return false;
            }
            ObservationKey that = (ObservationKey) other;
            return clanId == that.clanId && consumer.equals(that.consumer);
        }

        @Override
        public int hashCode() {
            return Objects.hash(clanId, consumer);
        }
    }
}

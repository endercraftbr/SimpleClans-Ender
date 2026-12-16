package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEventType;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

final class InMemoryClanStateHub {

    private static final Map<String, InMemoryClanStateHub> HUBS = new ConcurrentHashMap<>();

    static InMemoryClanStateHub forGroup(String groupId) {
        return HUBS.computeIfAbsent(groupId, InMemoryClanStateHub::new);
    }

    static void resetAll() {
        HUBS.clear();
    }

    private final String groupId;
    private final List<StreamEntry> events = new CopyOnWriteArrayList<>();
    private final AtomicLong streamSequence = new AtomicLong();
    private final Map<String, InstanceLease> leases = new ConcurrentHashMap<>();
    private final Map<String, Long> leaseExpiry = new ConcurrentHashMap<>();
    private final Map<StateAggregate, WriteLock> locks = new ConcurrentHashMap<>();
    private final Map<UUID, Map<String, Long>> acknowledgements = new ConcurrentHashMap<>();
    private final Map<StateAggregate, Set<String>> observers = new ConcurrentHashMap<>();
    private final Map<StateAggregate, Long> releasedVersions = new ConcurrentHashMap<>();
    private final Map<StateAggregate, Long> openFences = new ConcurrentHashMap<>();
    private final List<InMemoryClanStateTransport> subscribers = new CopyOnWriteArrayList<>();

    private InMemoryClanStateHub(String groupId) {
        this.groupId = groupId;
    }

    void register(InMemoryClanStateTransport transport) {
        subscribers.add(transport);
    }

    void unregister(InMemoryClanStateTransport transport) {
        subscribers.remove(transport);
    }

    String publish(StateEvent event) {
        if (!groupId.equals(event.getGroupId())) {
            throw new IllegalArgumentException("event group mismatch");
        }
        String streamId = Long.toString(streamSequence.incrementAndGet());
        events.add(new StreamEntry(streamId, event));
        StateAggregate aggregate = event.getAggregate();
        if (event.getType() == StateEventType.FENCE) {
            openFences.put(aggregate, event.getStateVersion());
        } else if (event.getType() == StateEventType.RELEASE) {
            releasedVersions.put(aggregate, event.getStateVersion());
            openFences.remove(aggregate);
        }
        for (InMemoryClanStateTransport subscriber : subscribers) {
            subscriber.deliver(event);
        }
        return streamId;
    }

    Set<InstanceLease> requiredInstances(StateAggregate aggregate) {
        purgeExpiredLeases();
        Set<InstanceLease> required = new HashSet<>();
        for (InstanceLease lease : leases.values()) {
            if (!groupId.equals(lease.getGroupId())) {
                continue;
            }
            if (!isLeaseAlive(lease.getServerId())) {
                continue;
            }
            if (lease.getRole() == StateInstanceRole.FULL) {
                required.add(lease);
            }
        }
        Set<String> observerServers = observers.getOrDefault(aggregate, Collections.emptySet());
        for (String serverId : observerServers) {
            InstanceLease lease = leases.get(serverId);
            if (lease != null && isLeaseAlive(serverId)) {
                required.add(lease);
            }
        }
        return required;
    }

    boolean acquireWriteLock(StateAggregate aggregate, UUID token, Duration ttl) {
        purgeExpiredLocks();
        WriteLock current = locks.get(aggregate);
        long expiresAt = System.currentTimeMillis() + ttl.toMillis();
        if (current == null || current.expiresAt <= System.currentTimeMillis()) {
            locks.put(aggregate, new WriteLock(token, expiresAt));
            return true;
        }
        return false;
    }

    void renewWriteLock(StateAggregate aggregate, UUID token, Duration ttl) {
        WriteLock current = locks.get(aggregate);
        if (current == null || !current.token.equals(token)) {
            throw new IllegalStateException("lock token mismatch");
        }
        current.expiresAt = System.currentTimeMillis() + ttl.toMillis();
    }

    void releaseWriteLock(StateAggregate aggregate, UUID token) {
        WriteLock current = locks.get(aggregate);
        if (current != null && current.token.equals(token)) {
            locks.remove(aggregate);
        }
    }

    void acknowledge(UUID eventId, String serverId, long version) {
        acknowledgements
                .computeIfAbsent(eventId, ignored -> new ConcurrentHashMap<>())
                .put(serverId, version);
    }

    Set<String> acknowledgements(UUID eventId) {
        Map<String, Long> acks = acknowledgements.get(eventId);
        if (acks == null) {
            return Collections.emptySet();
        }
        return Collections.unmodifiableSet(new HashSet<>(acks.keySet()));
    }

    long acknowledgementVersion(UUID eventId, String serverId) {
        Map<String, Long> acks = acknowledgements.get(eventId);
        if (acks == null) {
            return -1L;
        }
        return acks.getOrDefault(serverId, -1L);
    }

    void publishLease(InstanceLease lease, Duration ttl) {
        if (!groupId.equals(lease.getGroupId())) {
            throw new IllegalArgumentException("lease group mismatch");
        }
        InstanceLease existing = leases.get(lease.getServerId());
        if (existing != null && isLeaseAlive(lease.getServerId()) && !existing.equals(lease)) {
            throw new IllegalStateException("duplicate live server-id: " + lease.getServerId());
        }
        leases.put(lease.getServerId(), lease);
        leaseExpiry.put(lease.getServerId(), System.currentTimeMillis() + ttl.toMillis());
    }

    void removeLease(String serverId) {
        leases.remove(serverId);
        leaseExpiry.remove(serverId);
    }

    void observe(StateAggregate aggregate, String serverId) {
        observers.computeIfAbsent(aggregate, ignored -> ConcurrentHashMap.newKeySet()).add(serverId);
    }

    void stopObserving(StateAggregate aggregate, String serverId) {
        Set<String> set = observers.get(aggregate);
        if (set != null) {
            set.remove(serverId);
        }
    }

    boolean hasOpenFence(StateAggregate aggregate) {
        return openFences.containsKey(aggregate);
    }

    long latestReleasedVersion(StateAggregate aggregate) {
        return releasedVersions.getOrDefault(aggregate, 0L);
    }

    List<StreamEntry> events() {
        return Collections.unmodifiableList(events);
    }

    private boolean isLeaseAlive(String serverId) {
        Long expiry = leaseExpiry.get(serverId);
        return expiry != null && expiry > System.currentTimeMillis();
    }

    private void purgeExpiredLeases() {
        long now = System.currentTimeMillis();
        for (Map.Entry<String, Long> entry : new ArrayList<>(leaseExpiry.entrySet())) {
            if (entry.getValue() <= now) {
                leaseExpiry.remove(entry.getKey());
            }
        }
    }

    private void purgeExpiredLocks() {
        long now = System.currentTimeMillis();
        for (Map.Entry<StateAggregate, WriteLock> entry : new ArrayList<>(locks.entrySet())) {
            if (entry.getValue().expiresAt <= now) {
                locks.remove(entry.getKey());
            }
        }
    }

    static final class StreamEntry {
        private final String streamId;
        private final StateEvent event;

        StreamEntry(String streamId, StateEvent event) {
            this.streamId = streamId;
            this.event = event;
        }

        String getStreamId() {
            return streamId;
        }

        StateEvent getEvent() {
            return event;
        }
    }

    private static final class WriteLock {
        private final UUID token;
        private long expiresAt;

        WriteLock(UUID token, long expiresAt) {
            this.token = token;
            this.expiresAt = expiresAt;
        }
    }
}

package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEventType;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.StreamEntry;
import redis.clients.jedis.StreamEntryID;
import redis.clients.jedis.params.SetParams;

import java.time.Duration;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class RedisStreamClanStateTransport implements ClanStateTransport {

    private static final String RELEASE_SCRIPT =
            "local stream=KEYS[1];local released=KEYS[2];local fence=KEYS[3];"
                    + "local version=tonumber(ARGV[1]);local current=redis.call('get',released);"
                    + "if current and tonumber(current) >= version then return current end;"
                    + "redis.call('set',released,version);redis.call('del',fence);return version";

    private static final String RENEW_LOCK_SCRIPT =
            "if redis.call('get',KEYS[1])==ARGV[1] then return redis.call('pexpire',KEYS[1],ARGV[2]) else return 0 end";

    private static final String RELEASE_LOCK_SCRIPT =
            "if redis.call('get',KEYS[1])==ARGV[1] then return redis.call('del',KEYS[1]) else return 0 end";

    private final JedisPool pool;
    private final String groupId;
    private final String serverId;
    private final String buildFingerprint;
    private final int schemaVersion;
    private final Duration leaseTtl;
    private final Duration pollInterval;
    private final ExecutorService redisExecutor;
    private final ExecutorService consumerExecutor;
    private final AtomicBoolean running = new AtomicBoolean();
    private volatile StateEventHandler handler;

    public RedisStreamClanStateTransport(
            JedisPool pool,
            String groupId,
            String serverId,
            String buildFingerprint,
            int schemaVersion,
            Duration leaseTtl,
            Duration pollInterval) {
        this.pool = pool;
        this.groupId = groupId;
        this.serverId = serverId;
        this.buildFingerprint = buildFingerprint;
        this.schemaVersion = schemaVersion;
        this.leaseTtl = leaseTtl;
        this.pollInterval = pollInterval;
        this.redisExecutor = Executors.newFixedThreadPool(2, r -> {
            Thread thread = new Thread(r, "redis-state-io-" + serverId);
            thread.setDaemon(true);
            return thread;
        });
        this.consumerExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, "redis-state-consumer-" + serverId);
            thread.setDaemon(true);
            return thread;
        });
    }

    @Override
    public void start(StateEventHandler handler) {
        this.handler = handler;
        if (!running.compareAndSet(false, true)) {
            return;
        }
        consumerExecutor.execute(this::consumeLoop);
    }

    @Override
    public CompletableFuture<Set<InstanceLease>> requiredInstances(StateAggregate aggregate) {
        return supply(() -> {
            Set<InstanceLease> required = new HashSet<>();
            try (Jedis jedis = pool.getResource()) {
                Set<String> serverIds = jedis.smembers(RedisStateKeys.instanceIndex(groupId));
                if (serverIds != null) {
                    for (String leasedServerId : serverIds) {
                        String payload = jedis.get(RedisStateKeys.instanceLease(groupId, leasedServerId));
                        if (payload == null) {
                            jedis.srem(RedisStateKeys.instanceIndex(groupId), leasedServerId);
                            continue;
                        }
                        InstanceLease lease = StateEventCodec.decodeLease(payload);
                        if (lease.getRole() == StateInstanceRole.FULL) {
                            required.add(lease);
                        }
                    }
                }
                String observerKey = RedisStateKeys.observers(groupId, aggregate.getType(), aggregate.getId());
                Set<String> observerServers = jedis.smembers(observerKey);
                if (observerServers != null) {
                    for (String observerServerId : observerServers) {
                        String leaseKey = RedisStateKeys.instanceLease(groupId, observerServerId);
                        String payload = jedis.get(leaseKey);
                        if (payload != null) {
                            required.add(StateEventCodec.decodeLease(payload));
                        } else {
                            jedis.srem(observerKey, observerServerId);
                        }
                    }
                }
            }
            return required;
        });
    }

    @Override
    public CompletableFuture<Boolean> acquireWriteLock(StateAggregate aggregate, UUID token, Duration ttl) {
        return supply(() -> {
            String key = RedisStateKeys.writeLock(groupId, aggregate.getType(), aggregate.getId());
            try (Jedis jedis = pool.getResource()) {
                String result = jedis.set(key, token.toString(), SetParams.setParams().nx().px(ttl.toMillis()));
                return "OK".equals(result);
            }
        });
    }

    @Override
    public CompletableFuture<Void> renewWriteLock(StateAggregate aggregate, UUID token, Duration ttl) {
        return run(() -> {
            String key = RedisStateKeys.writeLock(groupId, aggregate.getType(), aggregate.getId());
            try (Jedis jedis = pool.getResource()) {
                Object result = jedis.eval(RENEW_LOCK_SCRIPT,
                        Collections.singletonList(key),
                        java.util.Arrays.asList(token.toString(), Long.toString(ttl.toMillis())));
                if (!Long.valueOf(1L).equals(result)) {
                    throw new IllegalStateException("lock token mismatch");
                }
            }
        });
    }

    @Override
    public CompletableFuture<Void> releaseWriteLock(StateAggregate aggregate, UUID token) {
        return run(() -> {
            String key = RedisStateKeys.writeLock(groupId, aggregate.getType(), aggregate.getId());
            try (Jedis jedis = pool.getResource()) {
                jedis.eval(RELEASE_LOCK_SCRIPT,
                        Collections.singletonList(key),
                        Collections.singletonList(token.toString()));
            }
        });
    }

    @Override
    public CompletableFuture<String> publish(StateEvent event) {
        return supply(() -> {
            if (!groupId.equals(event.getGroupId())) {
                throw new IllegalArgumentException("event group mismatch");
            }
            String streamKey = RedisStateKeys.eventsStream(groupId);
            Map<String, String> fields = StateEventCodec.encode(event);
            try (Jedis jedis = pool.getResource()) {
                StreamEntryID streamId = jedis.xadd(streamKey, StreamEntryID.NEW_ENTRY, fields);
                StateAggregate aggregate = event.getAggregate();
                if (event.getType() == StateEventType.FENCE) {
                    String fenceKey = RedisStateKeys.fence(groupId, aggregate.getType(), aggregate.getId());
                    jedis.set(fenceKey, Long.toString(event.getStateVersion()));
                } else if (event.getType() == StateEventType.RELEASE) {
                    String releasedKey = RedisStateKeys.released(groupId, aggregate.getType(), aggregate.getId());
                    String fenceKey = RedisStateKeys.fence(groupId, aggregate.getType(), aggregate.getId());
                    jedis.eval(RELEASE_SCRIPT,
                            java.util.Arrays.asList(streamKey, releasedKey, fenceKey),
                            Collections.singletonList(Long.toString(event.getStateVersion())));
                }
                return streamId.toString();
            }
        });
    }

    @Override
    public CompletableFuture<Void> acknowledge(UUID eventId, String serverId, long version) {
        return run(() -> {
            String key = RedisStateKeys.acks(groupId, eventId.toString());
            try (Jedis jedis = pool.getResource()) {
                jedis.hset(key, serverId, Long.toString(version));
            }
        });
    }

    @Override
    public CompletableFuture<Set<String>> acknowledgements(UUID eventId) {
        return supply(() -> {
            String key = RedisStateKeys.acks(groupId, eventId.toString());
            try (Jedis jedis = pool.getResource()) {
                Map<String, String> values = jedis.hgetAll(key);
                if (values == null || values.isEmpty()) {
                    return Collections.emptySet();
                }
                return Collections.unmodifiableSet(new HashSet<>(values.keySet()));
            }
        });
    }

    @Override
    public CompletableFuture<Void> publishLease(InstanceLease lease) {
        return run(() -> {
            if (!groupId.equals(lease.getGroupId())) {
                throw new IllegalArgumentException("lease group mismatch");
            }
            if (!serverId.equals(lease.getServerId())) {
                throw new IllegalArgumentException("lease server mismatch");
            }
            String key = RedisStateKeys.instanceLease(groupId, lease.getServerId());
            try (Jedis jedis = pool.getResource()) {
                String existing = jedis.get(key);
                if (existing != null) {
                    InstanceLease current = StateEventCodec.decodeLease(existing);
                    if (!current.getServerId().equals(lease.getServerId())) {
                        throw new IllegalStateException("duplicate live server-id");
                    }
                }
                jedis.setex(key, (int) leaseTtl.getSeconds(), StateEventCodec.encodeLease(lease));
                jedis.sadd(RedisStateKeys.instanceIndex(groupId), lease.getServerId());
            }
        });
    }

    @Override
    public CompletableFuture<Void> removeLease(String serverId) {
        return run(() -> {
            try (Jedis jedis = pool.getResource()) {
                jedis.del(RedisStateKeys.instanceLease(groupId, serverId));
                jedis.srem(RedisStateKeys.instanceIndex(groupId), serverId);
            }
        });
    }

    @Override
    public CompletableFuture<Void> observe(StateAggregate aggregate, String serverId) {
        return run(() -> {
            String key = RedisStateKeys.observers(groupId, aggregate.getType(), aggregate.getId());
            try (Jedis jedis = pool.getResource()) {
                jedis.sadd(key, serverId);
            }
        });
    }

    @Override
    public CompletableFuture<Void> stopObserving(StateAggregate aggregate, String serverId) {
        return run(() -> {
            String key = RedisStateKeys.observers(groupId, aggregate.getType(), aggregate.getId());
            try (Jedis jedis = pool.getResource()) {
                jedis.srem(key, serverId);
            }
        });
    }

    @Override
    public CompletableFuture<Boolean> hasOpenFence(StateAggregate aggregate) {
        return supply(() -> {
            String key = RedisStateKeys.fence(groupId, aggregate.getType(), aggregate.getId());
            try (Jedis jedis = pool.getResource()) {
                return jedis.exists(key);
            }
        });
    }

    @Override
    public CompletableFuture<Long> latestReleasedVersion(StateAggregate aggregate) {
        return supply(() -> {
            String key = RedisStateKeys.released(groupId, aggregate.getType(), aggregate.getId());
            try (Jedis jedis = pool.getResource()) {
                String value = jedis.get(key);
                if (value == null) {
                    return 0L;
                }
                return Long.parseLong(value);
            }
        });
    }

    @Override
    public void close() {
        running.set(false);
        consumerExecutor.shutdownNow();
        redisExecutor.shutdownNow();
    }

    private void consumeLoop() {
        String streamKey = RedisStateKeys.eventsStream(groupId);
        String consumerGroup = consumerGroupName(serverId);
        String consumerName = "consumer-" + serverId;
        ensureConsumerGroup(streamKey, consumerGroup);
        while (running.get()) {
            try (Jedis jedis = pool.getResource()) {
                List<Map.Entry<String, List<StreamEntry>>> messages = jedis.xreadGroup(
                        consumerGroup,
                        consumerName,
                        1,
                        (int) pollInterval.toMillis(),
                        false,
                        new AbstractMap.SimpleImmutableEntry<>(streamKey, StreamEntryID.UNRECEIVED_ENTRY));
                if (messages == null || messages.isEmpty()) {
                    continue;
                }
                for (Map.Entry<String, List<StreamEntry>> entry : messages) {
                    for (StreamEntry streamEntry : entry.getValue()) {
                        deliver(streamEntry, jedis, streamKey, consumerGroup);
                    }
                }
            } catch (Exception ignored) {
                sleepQuietly(pollInterval);
            }
        }
    }

    private void deliver(StreamEntry streamEntry, Jedis jedis, String streamKey, String consumerGroup) {
        StateEvent event = StateEventCodec.decode(streamEntry.getFields());
        StateEventHandler currentHandler = handler;
        if (currentHandler != null) {
            currentHandler.onEvent(event);
        }
        jedis.xack(streamKey, consumerGroup, streamEntry.getID());
    }

    private void ensureConsumerGroup(String streamKey, String consumerGroup) {
        try (Jedis jedis = pool.getResource()) {
            try {
                jedis.xgroupCreate(streamKey, consumerGroup, StreamEntryID.LAST_ENTRY, true);
            } catch (Exception ignored) {
                // group already exists
            }
        }
    }

    static String consumerGroupName(String serverId) {
        return "sc-state-" + RedisStateKeys.escapeServerId(serverId);
    }

    private <T> CompletableFuture<T> supply(RedisSupplier<T> supplier) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return supplier.get();
            } catch (RuntimeException ex) {
                throw ex;
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        }, redisExecutor);
    }

    private CompletableFuture<Void> run(RedisRunnable runnable) {
        return CompletableFuture.runAsync(() -> {
            try {
                runnable.run();
            } catch (RuntimeException ex) {
                throw ex;
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        }, redisExecutor);
    }

    private static void sleepQuietly(Duration duration) {
        try {
            TimeUnit.MILLISECONDS.sleep(duration.toMillis());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    @FunctionalInterface
    private interface RedisSupplier<T> {
        T get() throws Exception;
    }

    @FunctionalInterface
    private interface RedisRunnable {
        void run() throws Exception;
    }
}

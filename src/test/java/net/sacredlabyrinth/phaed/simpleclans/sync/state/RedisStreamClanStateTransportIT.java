package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEventType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;

import java.net.URI;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "REDIS_TEST_URI", matches = ".+")
class RedisStreamClanStateTransportIT {

    private static final String GROUP = "it-survival";

    private JedisPool pool;
    private RedisStreamClanStateTransport publisher;
    private RedisStreamClanStateTransport consumer;

    @BeforeEach
    void setUp() {
        pool = new JedisPool(URI.create(System.getenv("REDIS_TEST_URI")));
        flushGroupKeys();
        publisher = transport("pub-1");
        consumer = transport("sub-1");
    }

    @AfterEach
    void tearDown() {
        if (publisher != null) {
            publisher.close();
        }
        if (consumer != null) {
            consumer.close();
        }
        flushGroupKeys();
        if (pool != null) {
            pool.close();
        }
    }

    @Test
    void publishIsReceivedByIndependentConsumerGroup() throws Exception {
        CopyOnWriteArrayList<StateEvent> received = new CopyOnWriteArrayList<>();
        consumer.start(received::add);
        publisher.publishLease(lease("pub-1")).get(2, TimeUnit.SECONDS);
        consumer.publishLease(lease("sub-1")).get(2, TimeUnit.SECONDS);

        StateAggregate aggregate = StateAggregate.clan(7L);
        StateEvent event = new StateEvent(
                UUID.randomUUID(),
                GROUP,
                aggregate,
                1L,
                StateEventType.SNAPSHOT,
                "{}",
                System.currentTimeMillis());
        String streamId = publisher.publish(event).get(2, TimeUnit.SECONDS);

        long deadline = System.currentTimeMillis() + 5_000L;
        while (System.currentTimeMillis() < deadline && received.isEmpty()) {
            Thread.sleep(50L);
        }
        assertFalse(received.isEmpty());
        assertEquals(event.getEventId(), received.get(0).getEventId());
        assertFalse(streamId.isEmpty());
    }

    @Test
    void writeLockUsesTokenBoundLease() throws Exception {
        StateAggregate aggregate = StateAggregate.clan(9L);
        UUID token = UUID.randomUUID();
        assertTrue(publisher.acquireWriteLock(aggregate, token, Duration.ofSeconds(2)).get());
        assertFalse(consumer.acquireWriteLock(aggregate, UUID.randomUUID(), Duration.ofSeconds(2)).get());
        publisher.releaseWriteLock(aggregate, token).get();
        assertTrue(consumer.acquireWriteLock(aggregate, UUID.randomUUID(), Duration.ofSeconds(2)).get());
    }

    @Test
    void releaseUpdatesLatestReleasedVersion() throws Exception {
        StateAggregate aggregate = StateAggregate.clan(3L);
        StateEvent release = new StateEvent(
                UUID.randomUUID(),
                GROUP,
                aggregate,
                4L,
                StateEventType.RELEASE,
                "",
                System.currentTimeMillis());
        publisher.publish(release).get(2, TimeUnit.SECONDS);
        assertEquals(4L, publisher.latestReleasedVersion(aggregate).get().longValue());
    }

    @Test
    void requiredInstancesIncludeFullAndObservingServers() throws Exception {
        publisher.publishLease(lease("pub-1")).get();
        consumer.publishLease(new InstanceLease(
                "sub-1", GROUP, StateInstanceRole.EVENT_OBSERVER, "build", StateEvent.SCHEMA_VERSION, "ACTIVE",
                System.currentTimeMillis())).get();
        StateAggregate aggregate = StateAggregate.clan(11L);
        consumer.observe(aggregate, "sub-1").get();

        Set<InstanceLease> required = publisher.requiredInstances(aggregate).get();
        assertEquals(2, required.size());
    }

    private RedisStreamClanStateTransport transport(String serverId) {
        return new RedisStreamClanStateTransport(
                pool,
                GROUP,
                serverId,
                "build-it",
                StateEvent.SCHEMA_VERSION,
                Duration.ofSeconds(30),
                Duration.ofMillis(100));
    }

    private static InstanceLease lease(String serverId) {
        return new InstanceLease(
                serverId,
                GROUP,
                StateInstanceRole.FULL,
                "build-it",
                StateEvent.SCHEMA_VERSION,
                "ACTIVE",
                System.currentTimeMillis());
    }

    private void flushGroupKeys() {
        try (Jedis jedis = pool.getResource()) {
            Set<String> keys = jedis.keys("simpleclans:state:v3:" + GROUP + ":*");
            if (keys != null && !keys.isEmpty()) {
                jedis.del(keys.toArray(new String[0]));
            }
        }
    }
}

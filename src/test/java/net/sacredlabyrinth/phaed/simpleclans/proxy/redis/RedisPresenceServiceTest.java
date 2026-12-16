package net.sacredlabyrinth.phaed.simpleclans.proxy.redis;

import net.sacredlabyrinth.phaed.simpleclans.proxy.NetworkPlayerRef;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.Arrays;
import java.util.Optional;

import org.bukkit.entity.Player;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedisPresenceServiceTest {

    @Test
    void keysAreVersionedAndIsolatedByGroup() {
        assertEquals("simpleclans:presence:v2:survival:player:sepharoth",
                RedisPresenceService.playerKey("simpleclans:presence", "survival", "Sepharoth"));
        assertEquals("simpleclans:presence:v2:survival-coragem:players",
                RedisPresenceService.indexKey("simpleclans:presence", "survival-coragem"));
    }

    @Test
    void presencePayloadPreservesUuidNameAndServer() {
        UUID uuid = UUID.fromString("fb7a7001-3f5a-46d5-9a71-6a46555ab076");
        String payload = RedisPresenceService.encode(new NetworkPlayerRef(uuid, "Sepharoth", "survival-coragem"), 123L);

        assertEquals(new NetworkPlayerRef(uuid, "Sepharoth", "survival-coragem"),
                RedisPresenceService.decode(payload));
    }

    @Test
    void malformedOrUnknownPayloadIsIgnored() {
        assertNull(RedisPresenceService.decode("v1|server|uuid|name|123"));
        assertNull(RedisPresenceService.decode("v2|server|not-a-uuid|name|123"));
    }

    @Test
    void findPresenceReturnsDecodedRef() {
        JedisPool pool = mock(JedisPool.class);
        Jedis jedis = mock(Jedis.class);
        UUID uuid = UUID.randomUUID();
        String payload = RedisPresenceService.encode(
                new NetworkPlayerRef(uuid, "Sepharoth", "survival-coragem"), 123L);
        when(pool.getResource()).thenReturn(jedis);
        when(jedis.get("simpleclans:presence:v2:survival:player:sepharoth")).thenReturn(payload);
        RedisPresenceService service = new RedisPresenceService(
                pool, "simpleclans:presence", "survival", "survival-1", 45);

        Optional<NetworkPlayerRef> found = service.findPresence("Sepharoth");

        assertTrue(found.isPresent());
        assertEquals(uuid, found.get().getUuid());
        assertEquals("survival-coragem", found.get().getServerId());
    }

    @Test
    void findPresenceReturnsEmptyWhenAbsent() {
        JedisPool pool = mock(JedisPool.class);
        Jedis jedis = mock(Jedis.class);
        when(pool.getResource()).thenReturn(jedis);
        when(jedis.get(anyString())).thenReturn(null);
        RedisPresenceService service = new RedisPresenceService(
                pool, "simpleclans:presence", "survival", "survival-1", 45);

        assertFalse(service.findPresence("Nobody").isPresent());
    }

    @Test
    void findPresenceIgnoresMalformedPayload() {
        JedisPool pool = mock(JedisPool.class);
        Jedis jedis = mock(Jedis.class);
        when(pool.getResource()).thenReturn(jedis);
        when(jedis.get(anyString())).thenReturn("broken");
        RedisPresenceService service = new RedisPresenceService(
                pool, "simpleclans:presence", "survival", "survival-1", 45);

        assertFalse(service.findPresence("Sepharoth").isPresent());
    }

    @Test
    void logoutUsesServerAndUuidCompareBeforeDeletingPresence() {
        JedisPool pool = mock(JedisPool.class);
        Jedis jedis = mock(Jedis.class);
        Player player = mock(Player.class);
        UUID uuid = UUID.randomUUID();
        when(pool.getResource()).thenReturn(jedis);
        when(player.getUniqueId()).thenReturn(uuid);
        when(player.getName()).thenReturn("Sepharoth");
        RedisPresenceService service = new RedisPresenceService(
                pool, "simpleclans:presence", "survival", "survival-1", 45);

        service.remove(player);

        verify(jedis).eval(anyString(), eq(Arrays.asList(
                        "simpleclans:presence:v2:survival:player:sepharoth",
                        "simpleclans:presence:v2:survival:players")),
                eq(Arrays.asList("v2|survival-1|" + uuid + "|", "sepharoth")));
    }
}

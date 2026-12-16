package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RedisStateKeysTest {

    @Test
    void keysUseVersionedNamespace() {
        assertEquals("simpleclans:state:v3:survival:events", RedisStateKeys.eventsStream("survival"));
        assertEquals("simpleclans:state:v3:survival:instances:srv-1",
                RedisStateKeys.instanceLease("survival", "srv-1"));
        assertEquals("simpleclans:state:v3:survival:locks:CLAN:42",
                RedisStateKeys.writeLock("survival", "CLAN", "42"));
        UUID eventId = UUID.fromString("fb7a7001-3f5a-46d5-9a71-6a46555ab076");
        assertEquals("simpleclans:state:v3:survival:acks:" + eventId.toString().toLowerCase(),
                RedisStateKeys.acks("survival", eventId.toString()));
        assertEquals("simpleclans:state:v3:survival:observers:PLAYER:fb7a7001-3f5a-46d5-9a71-6a46555ab076",
                RedisStateKeys.observers("survival", "PLAYER", "fb7a7001-3f5a-46d5-9a71-6a46555ab076"));
        assertEquals("simpleclans:state:v3:survival:released:CLAN:42",
                RedisStateKeys.released("survival", "CLAN", "42"));
    }

    @Test
    void groupsDoNotCollideWhenEscaped() {
        String groupA = "survival";
        String groupB = "survival.coragem";
        assertNotEquals(RedisStateKeys.eventsStream(groupA), RedisStateKeys.eventsStream(groupB));
        assertNotEquals(RedisStateKeys.writeLock(groupA, "CLAN", "1"),
                RedisStateKeys.writeLock(groupB, "CLAN", "1"));
    }

    @Test
    void rejectsUnsafeSegments() {
        assertThrows(IllegalArgumentException.class, () -> RedisStateKeys.eventsStream("survival:coragem"));
        assertThrows(IllegalArgumentException.class, () -> RedisStateKeys.instanceLease("survival", "srv/1"));
        assertThrows(IllegalArgumentException.class, () -> RedisStateKeys.writeLock("survival", "CLAN", "id with space"));
        assertThrows(IllegalArgumentException.class, () -> RedisStateKeys.acks("survival", "not-a-uuid"));
    }

    @Test
    void eventIdIsNormalizedToLowerCase() {
        String eventId = "FB7A7001-3F5A-46D5-9A71-6A46555AB076";
        assertEquals("fb7a7001-3f5a-46d5-9a71-6a46555ab076", RedisStateKeys.escapeEventId(eventId));
    }
}

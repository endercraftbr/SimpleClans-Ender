package net.sacredlabyrinth.phaed.simpleclans.proxy.redis;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RedisSyncCodecTest {

    private final RedisSyncCodec codec = new RedisSyncCodec();

    @Test
    void serializesAndDeserializesLeaguePointsChanged() {
        RedisSyncMessage message = new RedisSyncMessage(RedisSyncMessageType.LEAGUE_POINTS_CHANGED, "survival-1")
                .setPeriodSlug("mensal-2026-06")
                .setClanTag("abc");

        RedisSyncMessage decoded = codec.decode(codec.encode(message));

        assertNotNull(decoded);
        assertEquals(RedisSyncMessageType.LEAGUE_POINTS_CHANGED, decoded.getType());
        assertEquals("survival-1", decoded.getSourceServerId());
        assertEquals("mensal-2026-06", decoded.getPeriodSlug());
        assertEquals("abc", decoded.getClanTag());
    }

    @Test
    void ignoresUnsupportedVersion() {
        String payload = "{\"version\":\"v2\",\"type\":\"CLAN_CHANGED\",\"sourceServerId\":\"survival-1\"}";

        assertNull(codec.decode(payload));
    }

    @Test
    void detectsSelfEvent() {
        RedisSyncMessage message = new RedisSyncMessage(RedisSyncMessageType.CLAN_CHANGED, "survival-1");

        assertTrue(message.isSelfEvent("survival-1"));
        assertFalse(message.isSelfEvent("survival-2"));
    }

    @Test
    void transientPayloadSurvivesRoundTrip() {
        RedisSyncMessage message = new RedisSyncMessage(RedisSyncMessageType.PRIVATE_MESSAGE, "survival-1")
                .setPlayerName("Tanz")
                .setPayload("{\"message\":\"oi\"}");

        RedisSyncMessage decoded = codec.decode(codec.encode(message));

        assertNotNull(decoded);
        assertEquals("Tanz", decoded.getPlayerName());
        assertEquals("{\"message\":\"oi\"}", decoded.getPayload());
    }
}

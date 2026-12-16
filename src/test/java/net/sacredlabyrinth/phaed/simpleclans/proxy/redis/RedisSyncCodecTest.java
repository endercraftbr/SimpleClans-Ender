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
        String payload = "{\"version\":\"v2\",\"type\":\"LEAGUE_PERIOD_CHANGED\",\"sourceServerId\":\"survival-1\"}";

        assertNull(codec.decode(payload));
    }

    @Test
    void ignoresUnknownOrMissingMessageType() {
        assertNull(codec.decode("{\"version\":\"v1\",\"sourceServerId\":\"survival-1\"}"));
        assertNull(codec.decode("{\"version\":\"v1\",\"type\":\"UPDATE_CLAN\",\"sourceServerId\":\"survival-1\"}"));
    }

    @Test
    void detectsSelfEvent() {
        RedisSyncMessage message = new RedisSyncMessage(RedisSyncMessageType.LEAGUE_PERIOD_CHANGED, "survival-1");

        assertTrue(message.isSelfEvent("survival-1"));
        assertFalse(message.isSelfEvent("survival-2"));
    }

    @Test
    void serializesClanThreadSyncWithPreviousTag() {
        RedisSyncMessage message = new RedisSyncMessage(RedisSyncMessageType.CLAN_THREAD_SYNC, "survival-1")
                .setPreviousClanTag("old")
                .setClanTag("new");

        RedisSyncMessage decoded = codec.decode(codec.encode(message));

        assertNotNull(decoded);
        assertEquals(RedisSyncMessageType.CLAN_THREAD_SYNC, decoded.getType());
        assertEquals("old", decoded.getPreviousClanTag());
        assertEquals("new", decoded.getClanTag());
    }

    @Test
    void serializesClanThreadChatPayload() {
        ClanThreadChatPayload payload = new ClanThreadChatPayload(
                ClanThreadChatPayload.Direction.MINECRAFT_TO_DISCORD,
                "abc",
                "00000000-0000-0000-0000-000000000001",
                "Tanz",
                "mensagem");
        RedisSyncMessage message = new RedisSyncMessage(RedisSyncMessageType.CLAN_THREAD_CHAT, "survival-1")
                .setClanTag("abc")
                .setPayload(codec.getGson().toJson(payload));

        RedisSyncMessage decoded = codec.decode(codec.encode(message));
        ClanThreadChatPayload decodedPayload = codec.getGson()
                .fromJson(decoded.getPayload(), ClanThreadChatPayload.class);

        assertNotNull(decoded);
        assertEquals(RedisSyncMessageType.CLAN_THREAD_CHAT, decoded.getType());
        assertEquals(ClanThreadChatPayload.Direction.MINECRAFT_TO_DISCORD, decodedPayload.getDirection());
        assertEquals("abc", decodedPayload.getClanTag());
        assertEquals("Tanz", decodedPayload.getPlayerName());
        assertEquals("mensagem", decodedPayload.getMessage());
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

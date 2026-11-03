package net.sacredlabyrinth.phaed.simpleclans.proxy;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class SyncEnvelopeTest {

    private final Gson gson = new Gson();

    @Test
    void serializesGroupIdForChatFiltering() {
        SyncEnvelope envelope = new SyncEnvelope("survival", "survival", "{\"channel\":\"CLAN\"}");

        SyncEnvelope restored = gson.fromJson(gson.toJson(envelope), SyncEnvelope.class);

        assertEquals("survival", restored.getServer());
        assertEquals("survival", restored.getGroupId());
        assertEquals("{\"channel\":\"CLAN\"}", restored.getData());
    }

    @Test
    void legacyEnvelopeWithoutGroupIdIsRejectedBySyncPolicy() {
        SyncEnvelope envelope = new SyncEnvelope("survival", "payload");

        SyncEnvelope restored = gson.fromJson(gson.toJson(envelope), SyncEnvelope.class);

        assertFalse(SyncGroupPolicy.accepts("survival", restored.getGroupId()));
    }
}

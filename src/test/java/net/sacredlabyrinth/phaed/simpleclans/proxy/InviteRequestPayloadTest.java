package net.sacredlabyrinth.phaed.simpleclans.proxy;

import com.google.gson.Gson;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class InviteRequestPayloadTest {

    private final Gson gson = new Gson();

    @Test
    void serializesAndDeserializesInvitePayload() {
        InviteRequestPayload payload = new InviteRequestPayload("sealin23", "ABC", "leader1", "join us");

        InviteRequestPayload restored = gson.fromJson(gson.toJson(payload), InviteRequestPayload.class);

        assertEquals("sealin23", restored.getTargetName());
        assertEquals("ABC", restored.getClanTag());
        assertEquals("leader1", restored.getRequesterName());
        assertEquals("join us", restored.getMessage());
    }

    @Test
    void allowsNullMessageForRemoteRebuild() {
        InviteRequestPayload payload = new InviteRequestPayload("sealin23", "ABC", "leader1", null);

        InviteRequestPayload restored = gson.fromJson(gson.toJson(payload), InviteRequestPayload.class);

        assertEquals("sealin23", restored.getTargetName());
        assertNull(restored.getMessage());
    }
}

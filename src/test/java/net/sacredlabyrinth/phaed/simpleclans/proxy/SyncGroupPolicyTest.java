package net.sacredlabyrinth.phaed.simpleclans.proxy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SyncGroupPolicyTest {

    @Test
    void acceptsMatchingGroupForMultiServerSync() {
        assertTrue(SyncGroupPolicy.accepts("survival", "survival"));
    }

    @Test
    void rejectsDifferentGroups() {
        assertFalse(SyncGroupPolicy.accepts("survival", "oneblock"));
        assertFalse(SyncGroupPolicy.accepts("oneblock", "survival"));
    }

    @Test
    void rejectsLegacyEnvelopeWithoutGroupId() {
        assertFalse(SyncGroupPolicy.accepts("survival", null));
        assertFalse(SyncGroupPolicy.accepts("survival", ""));
    }

    @Test
    void rejectsWhenLocalGroupIdMissing() {
        assertFalse(SyncGroupPolicy.accepts(null, "survival"));
        assertFalse(SyncGroupPolicy.accepts("", "survival"));
    }
}

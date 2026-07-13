package net.sacredlabyrinth.phaed.simpleclans.listeners;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

public class SCPlayerListenerTest {

    @Test
    public void getClanChatShortcutMessage() {
        assertEquals("hello", SCPlayerListener.getClanChatShortcutMessage("@hello"));
        assertEquals("§chello", SCPlayerListener.getClanChatShortcutMessage("§c@hello"));
        assertEquals("&chello", SCPlayerListener.getClanChatShortcutMessage("&c@hello"));
        assertNull(SCPlayerListener.getClanChatShortcutMessage("hello"));
        assertNull(SCPlayerListener.getClanChatShortcutMessage("@"));
        assertNull(SCPlayerListener.getClanChatShortcutMessage("§c@"));
    }
}

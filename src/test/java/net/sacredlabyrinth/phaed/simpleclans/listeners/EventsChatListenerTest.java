package net.sacredlabyrinth.phaed.simpleclans.listeners;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Confirms EventsChatListener owns only {@code @} shortcut and channel routing —
 * not tag display, quit/storage, requests, or proxy presence.
 */
public class EventsChatListenerTest {

    @Test
    public void shortcutParsesAtPrefixAndSkipsLeadingColorCodes() {
        assertNull(EventsChatListener.getClanChatShortcutMessage("hello"));
        assertNull(EventsChatListener.getClanChatShortcutMessage("@"));
        assertNull(EventsChatListener.getClanChatShortcutMessage("@   "));
        assertNotNull(EventsChatListener.getClanChatShortcutMessage("@clan hello"));
        assertNotNull(EventsChatListener.getClanChatShortcutMessage("&a@clan hello"));
        assertEqualsPreservingContent("clan hello",
                EventsChatListener.getClanChatShortcutMessage("@clan hello"));
        assertEqualsPreservingContent("&aclan hello",
                EventsChatListener.getClanChatShortcutMessage("&a@clan hello"));
    }

    @Test
    public void listenerSurfaceIsLimitedToChatRouting() {
        Set<String> methodNames = Arrays.stream(EventsChatListener.class.getDeclaredMethods())
                .map(Method::getName)
                .collect(Collectors.toSet());

        assertTrue(methodNames.contains("getClanChatShortcutMessage")
                || methodNames.contains("registerChatListener")
                || methodNames.contains("onChat"));

        assertFalse(methodNames.contains("handleChatTags"));
        assertFalse(methodNames.contains("onPlayerJoin"));
        assertFalse(methodNames.contains("onPlayerQuit"));
        assertFalse(methodNames.contains("onPlayerKick"));
        assertFalse(methodNames.contains("onPlayerRespawn"));
        assertFalse(methodNames.contains("onPlayerCommandPreprocess"));
        assertFalse(methodNames.contains("updatePlayerName"));
    }

    private static void assertEqualsPreservingContent(String expected, String actual) {
        assertNotNull(actual);
        org.junit.jupiter.api.Assertions.assertEquals(expected, actual);
    }
}

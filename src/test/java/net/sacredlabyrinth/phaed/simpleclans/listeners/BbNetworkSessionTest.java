package net.sacredlabyrinth.phaed.simpleclans.listeners;

import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.proxy.ProxyManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.BB_SHOW_ON_LOGIN;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.SYNC_ENABLED;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BbNetworkSessionTest {

    private SettingsManager settingsManager;
    private final Set<UUID> markedSessions = new HashSet<>();
    private ProxyManager proxyManager;
    private UUID playerId;

    @BeforeEach
    void setUp() {
        settingsManager = mock(SettingsManager.class);
        proxyManager = mock(ProxyManager.class);
        playerId = UUID.randomUUID();

        when(settingsManager.is(BB_SHOW_ON_LOGIN)).thenReturn(true);
        when(settingsManager.is(SYNC_ENABLED)).thenReturn(true);
        when(proxyManager.hasNetworkSession(any())).thenAnswer(invocation ->
                markedSessions.contains(invocation.getArgument(0)));
        doAnswer(invocation -> {
            markedSessions.add(invocation.getArgument(0));
            return null;
        }).when(proxyManager).markNetworkSession(any());
    }

    @Test
    void syncOffShowsBbOnEveryJoin() {
        when(settingsManager.is(SYNC_ENABLED)).thenReturn(false);

        assertTrue(shouldShow(playerId, true, true));
        assertTrue(shouldShow(playerId, true, true));

        assertTrue(markedSessions.isEmpty());
    }

    @Test
    void syncOnWithoutSessionShowsAndMarks() {
        assertTrue(shouldShow(playerId, true, true));
        assertTrue(markedSessions.contains(playerId));
    }

    @Test
    void syncOnWithExistingSessionSuppressesBb() {
        markedSessions.add(playerId);

        assertFalse(shouldShow(playerId, true, true));
    }

    @Test
    void doesNotShowWhenBbDisabledOrWithoutClan() {
        assertFalse(shouldShow(playerId, false, true));
        assertFalse(shouldShow(playerId, true, false));
        assertTrue(markedSessions.isEmpty());
    }

    @Test
    void doesNotShowWhenShowOnLoginDisabled() {
        when(settingsManager.is(BB_SHOW_ON_LOGIN)).thenReturn(false);

        assertFalse(shouldShow(playerId, true, true));
        assertTrue(markedSessions.isEmpty());
    }

    private boolean shouldShow(UUID uuid, boolean bbEnabled, boolean hasClan) {
        return SCPlayerListener.shouldShowBbOnLogin(settingsManager, proxyManager, uuid, bbEnabled, hasClan);
    }
}

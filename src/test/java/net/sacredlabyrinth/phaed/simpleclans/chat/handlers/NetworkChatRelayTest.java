package net.sacredlabyrinth.phaed.simpleclans.chat.handlers;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.chat.SCMessage.Source;
import net.sacredlabyrinth.phaed.simpleclans.managers.ChatManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.PermissionsManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SyncSettingsManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.PERFORMANCE_USE_BUNGEECORD;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NetworkChatRelayTest {

    private static MockedStatic<SimpleClans> simpleClansStatic;
    private static SimpleClans plugin;
    private static SettingsManager settingsManager;
    private static SyncSettingsManager syncSettingsManager;

    private static ProxyChatHandler proxyHandler;
    private static SpigotChatHandler spigotHandler;
    private static SpyChatHandler spyHandler;

    @BeforeAll
    static void initHandlers() {
        plugin = mock(SimpleClans.class);
        settingsManager = mock(SettingsManager.class);
        syncSettingsManager = mock(SyncSettingsManager.class);

        when(plugin.getSettingsManager()).thenReturn(settingsManager);
        when(plugin.getSyncSettingsManager()).thenReturn(syncSettingsManager);
        when(plugin.getChatManager()).thenReturn(mock(ChatManager.class));
        when(plugin.getPermissionsManager()).thenReturn(mock(PermissionsManager.class));

        simpleClansStatic = Mockito.mockStatic(SimpleClans.class);
        simpleClansStatic.when(SimpleClans::getInstance).thenReturn(plugin);

        proxyHandler = new ProxyChatHandler();
        spigotHandler = new SpigotChatHandler();
        spyHandler = new SpyChatHandler();
    }

    @AfterAll
    static void tearDownClass() {
        simpleClansStatic.close();
    }

    @BeforeEach
    void resetStubs() {
        reset(settingsManager, syncSettingsManager);
    }

    @Test
    void redisSyncEnablesNetworkRelay() {
        when(settingsManager.is(PERFORMANCE_USE_BUNGEECORD)).thenReturn(false);
        when(syncSettingsManager.isMultiInstanceRequested()).thenReturn(true);

        assertTrue(proxyHandler.canHandle(Source.SPIGOT));
        assertTrue(spigotHandler.canHandle(Source.PROXY));
        assertTrue(spyHandler.canHandle(Source.PROXY));
    }

    @Test
    void noSyncDisablesNetworkRelay() {
        when(settingsManager.is(PERFORMANCE_USE_BUNGEECORD)).thenReturn(false);
        when(syncSettingsManager.isMultiInstanceRequested()).thenReturn(false);

        assertFalse(proxyHandler.canHandle(Source.SPIGOT));
        assertFalse(spigotHandler.canHandle(Source.PROXY));
        assertFalse(spyHandler.canHandle(Source.PROXY));
    }

    @Test
    void bungeeCordEnablesNetworkRelay() {
        when(settingsManager.is(PERFORMANCE_USE_BUNGEECORD)).thenReturn(true);
        when(syncSettingsManager.isMultiInstanceRequested()).thenReturn(false);

        assertTrue(proxyHandler.canHandle(Source.SPIGOT));
        assertTrue(spigotHandler.canHandle(Source.PROXY));
        assertTrue(spyHandler.canHandle(Source.PROXY));
    }

    @Test
    void proxyHandlerIgnoresNonSpigotSources() {
        when(settingsManager.is(PERFORMANCE_USE_BUNGEECORD)).thenReturn(true);
        when(syncSettingsManager.isMultiInstanceRequested()).thenReturn(true);

        assertFalse(proxyHandler.canHandle(Source.PROXY));
        assertFalse(proxyHandler.canHandle(Source.DISCORD));
    }
}

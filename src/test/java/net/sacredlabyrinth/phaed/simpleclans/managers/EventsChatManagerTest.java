package net.sacredlabyrinth.phaed.simpleclans.managers;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.chat.ChatHandler;
import net.sacredlabyrinth.phaed.simpleclans.chat.handlers.DiscordChatHandler;
import net.sacredlabyrinth.phaed.simpleclans.chat.handlers.ProxyChatHandler;
import net.sacredlabyrinth.phaed.simpleclans.chat.handlers.SpigotChatHandler;
import net.sacredlabyrinth.phaed.simpleclans.chat.handlers.SpyChatHandler;
import net.sacredlabyrinth.phaed.simpleclans.runtime.ClanRuntime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class EventsChatManagerTest {

    private MockedStatic<SimpleClans> simpleClansStatic;
    private SimpleClans plugin;
    private SettingsManager settingsManager;

    @BeforeEach
    void setUp() {
        plugin = mock(SimpleClans.class);
        settingsManager = mock(SettingsManager.class);
        when(plugin.getSettingsManager()).thenReturn(settingsManager);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("EventsChatManagerTest"));
        when(plugin.getRuntime()).thenReturn(ClanRuntime.EVENTS);

        simpleClansStatic = Mockito.mockStatic(SimpleClans.class);
        simpleClansStatic.when(SimpleClans::getInstance).thenReturn(plugin);
    }

    @AfterEach
    void tearDown() {
        simpleClansStatic.close();
    }

    @Test
    public void eventsRuntimeRegistersOnlySpigotChatHandler() {
        ChatManager chatManager = new ChatManager(plugin);

        Set<Class<?>> handlerTypes = chatManager.getRegisteredHandlers().stream()
                .map(ChatHandler::getClass)
                .collect(Collectors.toSet());

        assertEquals(1, handlerTypes.size());
        assertTrue(handlerTypes.contains(SpigotChatHandler.class));
        assertTrue(handlerTypes.stream().noneMatch(DiscordChatHandler.class::equals));
        assertTrue(handlerTypes.stream().noneMatch(ProxyChatHandler.class::equals));
        assertTrue(handlerTypes.stream().noneMatch(SpyChatHandler.class::equals));
    }
}

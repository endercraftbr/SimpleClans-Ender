package net.sacredlabyrinth.phaed.simpleclans;

import net.sacredlabyrinth.phaed.simpleclans.proxy.ProxyManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class HelperNetworkOnlineTest {

    private SimpleClans previousInstance;

    @BeforeEach
    void setUp() throws Exception {
        previousInstance = SimpleClans.getInstance();
        ProxyManager proxyManager = mock(ProxyManager.class);
        when(proxyManager.isOnline("remote")).thenReturn(true);
        when(proxyManager.isOnline("offline")).thenReturn(false);

        SimpleClans plugin = mock(SimpleClans.class);
        when(plugin.getProxyManager()).thenReturn(proxyManager);
        setInstance(plugin);
    }

    @AfterEach
    void tearDown() throws Exception {
        setInstance(previousInstance);
    }

    @Test
    void stripOffLinePlayersIncludesNetworkOnlineMembers() {
        ClanPlayer remote = mock(ClanPlayer.class);
        when(remote.getName()).thenReturn("remote");
        when(remote.toPlayer()).thenReturn(null);

        ClanPlayer offline = mock(ClanPlayer.class);
        when(offline.getName()).thenReturn("offline");
        when(offline.toPlayer()).thenReturn(null);

        List<ClanPlayer> online = Helper.stripOffLinePlayers(Arrays.asList(remote, offline));

        assertEquals(1, online.size());
        assertEquals("remote", online.get(0).getName());
    }

    private static void setInstance(SimpleClans instance) throws Exception {
        Field field = SimpleClans.class.getDeclaredField("instance");
        field.setAccessible(true);
        field.set(null, instance);
    }
}

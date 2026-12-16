package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ActiveClanMirrorRegistryTest {

    private MockedStatic<SimpleClans> simpleClansStatic;
    private ClanManager clanManager;
    private ActiveClanMirrorRegistry registry;

    @BeforeEach
    void setUp() {
        SimpleClans plugin = mock(SimpleClans.class);
        Server server = mock(Server.class);
        OfflinePlayer offline = mock(OfflinePlayer.class);
        simpleClansStatic = Mockito.mockStatic(SimpleClans.class);
        simpleClansStatic.when(SimpleClans::getInstance).thenReturn(plugin);
        when(plugin.getServer()).thenReturn(server);
        when(server.getPlayer(any(UUID.class))).thenReturn(null);
        when(server.getOfflinePlayer(any(UUID.class))).thenReturn(offline);
        when(offline.getName()).thenReturn("Tester");

        clanManager = new ClanManager();
        registry = new ActiveClanMirrorRegistry(clanManager);
    }

    @AfterEach
    void tearDown() {
        simpleClansStatic.close();
    }

    @Test
    void materializeReusesSameInstanceAndRefreshesSnapshot() {
        Clan first = registry.materialize(new LeagueClanRef("survival", 5, "ALPHA", "Alpha"));
        Clan second = registry.materialize(new LeagueClanRef("survival", 5, "BETA", "Beta"));

        assertSame(first, second);
        assertTrue(first.isMirror());
        assertSame(first, clanManager.getClan("BETA"));
        assertNull(clanManager.getClan("ALPHA"));
    }

    @Test
    void attachAndDetachManageMirrorLifecycle() {
        UUID uuid = UUID.randomUUID();
        LeagueClanRef ref = new LeagueClanRef("survival", 5, "ALPHA", "Alpha");

        ClanPlayer cp = registry.attach(uuid, ref);
        assertNotNull(cp);
        Clan mirror = clanManager.getClan("ALPHA");
        assertNotNull(mirror);
        assertTrue(mirror.isMirror());
        assertSame(mirror, cp.getClan());

        registry.detach(uuid);
        assertNull(clanManager.getClan("ALPHA"));
    }

    @Test
    void clearRemovesAllMirrors() {
        registry.attach(UUID.randomUUID(), new LeagueClanRef("survival", 5, "ALPHA", "Alpha"));
        registry.attach(UUID.randomUUID(), new LeagueClanRef("survival", 6, "BETA", "Beta"));

        registry.clear();

        assertNull(clanManager.getClan("ALPHA"));
        assertNull(clanManager.getClan("BETA"));
    }

    @Test
    void ambiguousTagLookupReturnsNull() {
        registry.attach(UUID.randomUUID(), new LeagueClanRef("survival", 5, "ALPHA", "Alpha"));
        registry.attach(UUID.randomUUID(), new LeagueClanRef("oneblock", 7, "ALPHA", "Alpha"));

        assertNull(clanManager.getClan("ALPHA"));
    }

    @Test
    void findActiveClanReturnsAttachedRef() {
        UUID uuid = UUID.randomUUID();
        LeagueClanRef ref = new LeagueClanRef("survival", 5, "ALPHA", "Alpha");

        assertTrue(registry.findActiveClan(uuid).isEmpty());

        registry.attach(uuid, ref);

        assertEquals(ref, registry.findActiveClan(uuid).orElse(null));

        registry.detach(uuid);

        assertTrue(registry.findActiveClan(uuid).isEmpty());
    }
}

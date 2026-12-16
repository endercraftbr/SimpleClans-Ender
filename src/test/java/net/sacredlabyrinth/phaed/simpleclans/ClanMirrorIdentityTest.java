package net.sacredlabyrinth.phaed.simpleclans;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ClanMirrorIdentityTest {

    private static Clan mirror(String groupId, long clanId, String tag, String name) {
        return MirrorClanFactory.create(new LeagueClanRef(groupId, clanId, tag, name));
    }

    private static Clan normalClan(String tag) {
        Clan clan = new Clan();
        clan.setColorTag(tag);
        clan.setName(tag);
        return clan;
    }

    @Test
    void twoMirrorsEqualByIdentityDespiteDifferentSnapshot() {
        Clan a = mirror("survival", 5, "ALPHA", "Alpha");
        Clan b = mirror("survival", 5, "ALPHA-OLD", "Alpha Old");

        assertEquals(a, b);
        assertEquals(a.hashCode(), b.hashCode());
        assertTrue(a.isMirror());
        assertEquals(5L, a.getLeagueClanRef().orElseThrow(AssertionError::new).getClanId());
    }

    @Test
    void mirrorsFromDifferentOriginsWithSameTagAreNotEqual() {
        Clan a = mirror("survival", 5, "ALPHA", "Alpha");
        Clan differentGroup = mirror("oneblock", 5, "ALPHA", "Alpha");
        Clan differentClanId = mirror("survival", 9, "ALPHA", "Alpha");

        assertNotEquals(a, differentGroup);
        assertNotEquals(a, differentClanId);
    }

    @Test
    void mirrorNeverEqualsNormalClan() {
        Clan m = mirror("survival", 5, "ALPHA", "Alpha");
        Clan normal = normalClan("ALPHA");

        assertNotEquals(m, normal);
        assertNotEquals(normal, m);
    }

    @Test
    void normalClansStillEqualByTag() {
        assertEquals(normalClan("ALPHA"), normalClan("ALPHA"));
        assertEquals(normalClan("ALPHA").hashCode(), normalClan("ALPHA").hashCode());
        assertNotEquals(normalClan("ALPHA"), normalClan("BETA"));
    }

    @Test
    void compareToTiebreaksMirrorsByCompositeIdentity() {
        Clan low = mirror("survival", 5, "ALPHA", "Alpha");
        Clan high = mirror("survival", 9, "ALPHA", "Alpha");

        assertTrue(low.compareTo(high) < 0);
        assertTrue(high.compareTo(low) > 0);
        assertEquals(0, low.compareTo(mirror("survival", 5, "ALPHA", "whatever")));

        Clan beta = mirror("survival", 1, "BETA", "Beta");
        assertTrue(low.compareTo(beta) < 0);
    }

    @Test
    void ambiguousTagInGetClanReturnsNull() {
        try (MockedStatic<SimpleClans> statik = Mockito.mockStatic(SimpleClans.class)) {
            SimpleClans plugin = mock(SimpleClans.class);
            Server server = mock(Server.class);
            OfflinePlayer offline = mock(OfflinePlayer.class);
            statik.when(SimpleClans::getInstance).thenReturn(plugin);
            when(plugin.getServer()).thenReturn(server);
            when(server.getPlayer(any(UUID.class))).thenReturn(null);
            when(server.getOfflinePlayer(any(UUID.class))).thenReturn(offline);
            when(offline.getName()).thenReturn("Tester");

            ClanManager clanManager = new ClanManager();
            clanManager.attachMirrorPlayer(UUID.randomUUID(), new LeagueClanRef("survival", 5, "ALPHA", "Alpha"));
            assertSame(clanManager.getClan("ALPHA"), clanManager.getClan("ALPHA"));

            clanManager.attachMirrorPlayer(UUID.randomUUID(), new LeagueClanRef("oneblock", 7, "ALPHA", "Alpha"));
            assertNull(clanManager.getClan("ALPHA"));
        }
    }
}

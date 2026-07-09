package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import static net.sacredlabyrinth.phaed.simpleclans.ui.menus.ClanFrameFactory.ClanViewTarget;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MenuFrameRegistryTest {

    @Test
    void visitorOpeningClanProfileGetsProfileFrame() {
        Player visitor = mock(Player.class);
        Clan clan = mock(Clan.class);
        when(clan.isMember(visitor)).thenReturn(false);

        assertEquals(ClanViewTarget.PROFILE, ClanFrameFactory.resolveViewTarget(clan, visitor));
    }

    @Test
    void memberOpeningClanProfileRedirectsToDetails() {
        Player member = mock(Player.class);
        Clan clan = mock(Clan.class);
        when(clan.isMember(member)).thenReturn(true);

        assertEquals(ClanViewTarget.DETAILS, ClanFrameFactory.resolveViewTarget(clan, member));
    }

    @Test
    void visitorOpeningClanDetailsRedirectsToProfile() {
        Player visitor = mock(Player.class);
        Clan clan = mock(Clan.class);
        when(clan.isMember(visitor)).thenReturn(false);

        assertEquals(ClanViewTarget.PROFILE, ClanFrameFactory.resolveViewTarget(clan, visitor));
    }

    @Test
    void visitorCannotOpenMemberOnlyCoordsFrame() {
        Player visitor = mock(Player.class);
        Clan clan = mock(Clan.class);
        when(clan.isMember(visitor)).thenReturn(false);

        assertNull(memberOnlyFrame(clan, visitor));
    }

    @Test
    void memberCanOpenMemberOnlyCoordsFrame() {
        Player member = mock(Player.class);
        Clan clan = mock(Clan.class);
        when(clan.isMember(member)).thenReturn(true);

        assertEquals(Boolean.TRUE, memberOnlyFrame(clan, member));
    }

    private static Boolean memberOnlyFrame(Clan clan, Player viewer) {
        if (clan == null || !ClanFrameFactory.isClanMember(clan, viewer)) {
            return null;
        }
        return Boolean.TRUE;
    }
}

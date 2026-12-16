package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.Rank;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.frames.AddPermissionFrame;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.logging.Logger;

import static net.sacredlabyrinth.phaed.simpleclans.ui.menus.ClanFrameFactory.ClanViewTarget;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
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

    @Test
    void opensAddPermissionFrameForRankInMenuContext() {
        SimpleClans plugin = mock(SimpleClans.class);
        MenuManager menuManager = mock(MenuManager.class);
        Player viewer = mock(Player.class);
        SCFrame parent = mock(SCFrame.class);
        Clan clan = mock(Clan.class);
        Rank rank = new Rank("recruta");
        MenuContext context = new MenuContext(viewer);
        context.setClan(clan);
        context.putPlaceholder("rank_name", rank.getName());

        when(plugin.getMenuManager()).thenReturn(menuManager);
        when(plugin.getLogger()).thenReturn(mock(Logger.class));
        when(menuManager.createViewerContext(viewer)).thenReturn(new MenuContext(viewer));
        when(clan.getRank(rank.getName())).thenReturn(rank);

        try (MockedStatic<SimpleClans> simpleClans = Mockito.mockStatic(SimpleClans.class);
             MockedStatic<InventoryDrawer> inventoryDrawer = Mockito.mockStatic(InventoryDrawer.class)) {
            simpleClans.when(SimpleClans::getInstance).thenReturn(plugin);

            new MenuFrameRegistry().open("add-permission", parent, viewer, context);

            inventoryDrawer.verify(() -> InventoryDrawer.open(any(AddPermissionFrame.class)));
        }
    }

    private static Boolean memberOnlyFrame(Clan clan, Player viewer) {
        if (clan == null || !ClanFrameFactory.isClanMember(clan, viewer)) {
            return null;
        }
        return Boolean.TRUE;
    }
}

package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MenuPlaceholderResolverTest {

    @Test
    void explicitClanNameOverridesViewerClan() {
        MenuPlaceholderResolver resolver = new MenuPlaceholderResolver(null, null);
        Player viewer = mock(Player.class);
        when(viewer.getName()).thenReturn("Viewer");

        Clan viewerClan = mock(Clan.class);
        when(viewerClan.getName()).thenReturn("Ten Thousands");
        when(viewerClan.getColorTag()).thenReturn("&b[Ten]");
        when(viewerClan.getTag()).thenReturn("Ten");
        when(viewerClan.getSize()).thenReturn(5);
        when(viewerClan.getAllies()).thenReturn(Collections.emptyList());
        when(viewerClan.getRivals()).thenReturn(Collections.emptyList());

        MenuContext context = new MenuContext(viewer);
        context.setClan(viewerClan);
        context.putPlaceholder("clan_name", "Alpha Clan");

        String resolved = resolver.resolve("&fClã: &b{clan_name}", viewer, context);

        assertTrue(resolved.contains("Alpha Clan"));
        assertFalse(resolved.contains("Ten Thousands"));
    }

    @Test
    void explicitClanTagOverridesViewerClan() {
        MenuPlaceholderResolver resolver = new MenuPlaceholderResolver(null, null);
        Player viewer = mock(Player.class);
        when(viewer.getName()).thenReturn("Viewer");

        Clan viewerClan = mock(Clan.class);
        when(viewerClan.getName()).thenReturn("Ten Thousands");
        when(viewerClan.getColorTag()).thenReturn("&b[Ten]");
        when(viewerClan.getTag()).thenReturn("Ten");
        when(viewerClan.getSize()).thenReturn(5);
        when(viewerClan.getAllies()).thenReturn(Collections.emptyList());
        when(viewerClan.getRivals()).thenReturn(Collections.emptyList());

        MenuContext context = new MenuContext(viewer);
        context.setClan(viewerClan);
        context.putPlaceholder("clan_tag", "alpha");

        String resolved = resolver.resolve("&fTag: &b{clan_tag}", viewer, context);

        assertTrue(resolved.contains("alpha"));
        assertFalse(resolved.contains("Ten"));
    }

    @Test
    void fallsBackToViewerClanWhenNoExplicitPlaceholder() {
        ClanManager clanManager = mock(ClanManager.class);
        MenuPlaceholderResolver resolver = new MenuPlaceholderResolver(null, clanManager);
        Player viewer = mock(Player.class);
        UUID uuid = UUID.randomUUID();
        when(viewer.getUniqueId()).thenReturn(uuid);
        when(viewer.getName()).thenReturn("Viewer");

        Clan viewerClan = mock(Clan.class);
        when(viewerClan.getName()).thenReturn("Ten Thousands");
        when(viewerClan.getColorTag()).thenReturn("&b[Ten]");
        when(viewerClan.getTag()).thenReturn("Ten");
        when(viewerClan.getSize()).thenReturn(5);
        when(viewerClan.getAllies()).thenReturn(Collections.emptyList());
        when(viewerClan.getRivals()).thenReturn(Collections.emptyList());

        ClanPlayer clanPlayer = mock(ClanPlayer.class);
        when(clanPlayer.getClan()).thenReturn(viewerClan);
        when(clanManager.getCreateClanPlayer(uuid)).thenReturn(clanPlayer);

        MenuContext context = new MenuContext(viewer);

        String resolved = resolver.resolve("&fClã: &b{clan_name}", viewer, context);

        assertTrue(resolved.contains("Ten Thousands"));
    }

    @Test
    void resolveForCommandPreservesColorCodesInRankId() {
        MenuPlaceholderResolver resolver = new MenuPlaceholderResolver(null, null);
        Player viewer = mock(Player.class);
        when(viewer.getName()).thenReturn("Viewer");

        MenuContext context = new MenuContext(viewer);
        context.putPlaceholder("rank_name", "&1frozen_soul");

        String resolved = resolver.resolveForCommand(
                "rank permissions add {rank_name} stats", viewer, context);

        assertEquals("rank permissions add &1frozen_soul stats", resolved);
    }
}

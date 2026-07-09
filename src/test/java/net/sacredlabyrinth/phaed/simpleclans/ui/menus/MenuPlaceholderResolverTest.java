package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.managers.SyncSettingsManager;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MenuPlaceholderResolverTest {

    @Test
    void resolvesCustomContextPlaceholdersWithoutManagers() {
        MenuPlaceholderResolver resolver = new MenuPlaceholderResolver(null, null, null);
        Player player = mock(Player.class);
        MenuContext context = new MenuContext(player);
        context.putPlaceholder("position", "3");
        context.putPlaceholder("kdr", "1.5");

        assertEquals("Rank #3", resolver.resolve("Rank #{position}", player, context));
        assertTrue(resolver.resolveLore(java.util.Collections.singletonList("KDR: {kdr}"), player, context)
                .contains("KDR: 1.5"));
    }

    @Test
    void resolvesEconomyGroupFromSyncSettings() {
        SyncSettingsManager syncSettings = mock(SyncSettingsManager.class);
        when(syncSettings.getEconomyGroupId()).thenReturn("oneblock");

        MenuPlaceholderResolver resolver = new MenuPlaceholderResolver(null, null, syncSettings);
        Player player = mock(Player.class);
        MenuContext context = new MenuContext(player);

        assertEquals("Grupo: oneblock", resolver.resolve("Grupo: {economy_group}", player, context));
    }

    @Test
    void resolvesClanStatsFromContextClanNotViewer() {
        MenuPlaceholderResolver resolver = new MenuPlaceholderResolver(null, null, null);
        Player player = mock(Player.class);
        Clan viewedClan = mock(Clan.class);
        when(viewedClan.getTag()).thenReturn("ABC");
        when(viewedClan.getName()).thenReturn("Viewed");
        when(viewedClan.getColorTag()).thenReturn("&a[ABC]");
        when(viewedClan.getSize()).thenReturn(12);
        when(viewedClan.getAllies()).thenReturn(Arrays.asList("ALLY1", "ALLY2"));
        when(viewedClan.getRivals()).thenReturn(Collections.singletonList("RIVAL1"));

        MenuContext context = new MenuContext(player);
        context.setClan(viewedClan);

        assertEquals("Membros: 12", resolver.resolve("Membros: {members}", player, context));
        assertEquals("Aliados: 2", resolver.resolve("Aliados: {allies_count}", player, context));
        assertEquals("Rivais: 1", resolver.resolve("Rivais: {rivals_count}", player, context));
        assertEquals("Size: 12", resolver.resolve("Size: %simpleclans_clan_size%", player, context));
        assertEquals("Allies: 2", resolver.resolve("Allies: %simpleclans_clan_allies_count%", player, context));
        assertEquals("Rivals: 1", resolver.resolve("Rivals: %simpleclans_clan_rivals_count%", player, context));
    }
}

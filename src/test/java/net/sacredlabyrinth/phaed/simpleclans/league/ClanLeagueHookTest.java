package net.sacredlabyrinth.phaed.simpleclans.league;

import net.endercraft.clanleague.api.LeagueGroupRegistry;
import net.endercraft.clanleague.api.LeaguePointsService;
import net.endercraft.clanleague.api.LeagueQueryService;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ClanLeagueHookTest {

    @Test
    void unavailableWhenServicesMissing() {
        SimpleClans plugin = mock(SimpleClans.class);
        when(plugin.getSettingsManager()).thenReturn(mock(net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.class));

        ClanLeagueHook hook = new ClanLeagueHook(plugin, null, null, null, "survival");

        assertFalse(hook.isAvailable());
        assertNull(hook.queries());
        assertNull(hook.points());
        assertNull(hook.groups());
    }

    @Test
    void unavailableWhenGroupIdMissing() {
        SimpleClans plugin = mock(SimpleClans.class);
        when(plugin.getSettingsManager()).thenReturn(mock(net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.class));

        ClanLeagueHook hook = new ClanLeagueHook(plugin,
                mock(LeagueQueryService.class),
                mock(LeaguePointsService.class),
                mock(LeagueGroupRegistry.class),
                "");

        assertFalse(hook.isAvailable());
    }

    @Test
    void availableWhenAllServicesPresent() {
        SimpleClans plugin = mock(SimpleClans.class);
        when(plugin.getSettingsManager()).thenReturn(mock(net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.class));

        ClanLeagueHook hook = new ClanLeagueHook(plugin,
                mock(LeagueQueryService.class),
                mock(LeaguePointsService.class),
                mock(LeagueGroupRegistry.class),
                "survival");

        org.junit.jupiter.api.Assertions.assertTrue(hook.isAvailable());
    }
}

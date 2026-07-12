package net.sacredlabyrinth.phaed.simpleclans.league;

import net.endercraft.clanleague.api.LeagueGroupRegistry;
import net.endercraft.clanleague.api.LeaguePointsService;
import net.endercraft.clanleague.api.LeagueQueryService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class ClanLeagueHookTest {

    @Test
    void unavailableWhenServicesMissing() {
        ClanLeagueHook hook = ClanLeagueHook.forTests(null, null, null, "survival");

        assertFalse(hook.isAvailable());
        assertNull(hook.queries());
        assertNull(hook.points());
        assertNull(hook.groups());
    }

    @Test
    void unavailableWhenGroupIdMissing() {
        ClanLeagueHook hook = ClanLeagueHook.forTests(
                mock(LeagueQueryService.class),
                mock(LeaguePointsService.class),
                mock(LeagueGroupRegistry.class),
                "");

        assertFalse(hook.isAvailable());
    }

    @Test
    void availableWhenAllServicesPresent() {
        ClanLeagueHook hook = ClanLeagueHook.forTests(
                mock(LeagueQueryService.class),
                mock(LeaguePointsService.class),
                mock(LeagueGroupRegistry.class),
                "survival");

        assertTrue(hook.isAvailable());
    }
}

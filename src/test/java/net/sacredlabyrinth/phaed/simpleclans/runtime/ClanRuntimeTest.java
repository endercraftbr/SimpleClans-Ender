package net.sacredlabyrinth.phaed.simpleclans.runtime;

import net.sacredlabyrinth.phaed.simpleclans.league.LeagueRole;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClanRuntimeTest {

    @Test
    void parsesFullCaseInsensitiveAndTrimmed() {
        assertEquals(ClanRuntime.FULL, ClanRuntime.fromConfig("full"));
        assertEquals(ClanRuntime.FULL, ClanRuntime.fromConfig("FULL"));
        assertEquals(ClanRuntime.FULL, ClanRuntime.fromConfig("  Full  "));
    }

    @Test
    void parsesLeagueOnlyCaseInsensitive() {
        assertEquals(ClanRuntime.LEAGUE_ONLY, ClanRuntime.fromConfig("league-only"));
        assertEquals(ClanRuntime.LEAGUE_ONLY, ClanRuntime.fromConfig("LEAGUE-ONLY"));
        assertEquals(ClanRuntime.LEAGUE_ONLY, ClanRuntime.fromConfig("League-Only"));
    }

    @Test
    void parsesEventsCaseInsensitive() {
        assertEquals(ClanRuntime.EVENTS, ClanRuntime.fromConfig("events"));
        assertEquals(ClanRuntime.EVENTS, ClanRuntime.fromConfig("EVENTS"));
        assertEquals(ClanRuntime.EVENTS, ClanRuntime.fromConfig("Events"));
    }

    @Test
    void rejectsUnknownValues() {
        assertThrows(IllegalArgumentException.class, () -> ClanRuntime.fromConfig("node"));
        assertThrows(IllegalArgumentException.class, () -> ClanRuntime.fromConfig("core"));
        assertThrows(IllegalArgumentException.class, () -> ClanRuntime.fromConfig("league_only"));
        assertThrows(IllegalArgumentException.class, () -> ClanRuntime.fromConfig("bogus"));
    }

    @Test
    void rejectsNullOrBlankValues() {
        assertThrows(IllegalArgumentException.class, () -> ClanRuntime.fromConfig(null));
        assertThrows(IllegalArgumentException.class, () -> ClanRuntime.fromConfig(""));
        assertThrows(IllegalArgumentException.class, () -> ClanRuntime.fromConfig("   "));
    }

    @Test
    void fullSupportsOnlyNode() {
        assertTrue(ClanRuntime.FULL.supports(LeagueRole.NODE));
        assertFalse(ClanRuntime.FULL.supports(LeagueRole.CORE));
    }

    @Test
    void leagueOnlySupportsOnlyCore() {
        assertTrue(ClanRuntime.LEAGUE_ONLY.supports(LeagueRole.CORE));
        assertFalse(ClanRuntime.LEAGUE_ONLY.supports(LeagueRole.NODE));
    }

    @Test
    void eventsSupportsOnlyCore() {
        assertTrue(ClanRuntime.EVENTS.supports(LeagueRole.CORE));
        assertFalse(ClanRuntime.EVENTS.supports(LeagueRole.NODE));
    }

    @Test
    void validMatrixIsExactlyThreeCombinations() {
        assertTrue(ClanRuntime.FULL.supports(LeagueRole.NODE));
        assertTrue(ClanRuntime.LEAGUE_ONLY.supports(LeagueRole.CORE));
        assertTrue(ClanRuntime.EVENTS.supports(LeagueRole.CORE));

        for (ClanRuntime runtime : ClanRuntime.values()) {
            for (LeagueRole role : LeagueRole.values()) {
                boolean isOneOfTheThreeValidPairs =
                        (runtime == ClanRuntime.FULL && role == LeagueRole.NODE)
                                || (runtime == ClanRuntime.LEAGUE_ONLY && role == LeagueRole.CORE)
                                || (runtime == ClanRuntime.EVENTS && role == LeagueRole.CORE);
                assertEquals(isOneOfTheThreeValidPairs, runtime.supports(role),
                        "runtime=" + runtime + " role=" + role);
            }
        }
    }
}

package net.endercraft.clanleague.util;

import net.endercraft.clanleague.api.LeagueClanRef;
import net.endercraft.clanleague.api.LeagueScope;
import net.endercraft.clanleague.domain.LeagueOperation;
import net.endercraft.clanleague.domain.LeaguePointEntry;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LeagueAppliedPeriodsTest {

    @Test
    public void isPartialBothOnlyWhenSingleEntry() {
        assertTrue(LeagueAppliedPeriods.isPartialBoth(LeagueScope.BOTH, 1));
        assertFalse(LeagueAppliedPeriods.isPartialBoth(LeagueScope.BOTH, 2));
        assertFalse(LeagueAppliedPeriods.isPartialBoth(LeagueScope.MONTHLY, 1));
    }

    @Test
    public void formatLabelsUsesMonthlyAndSeasonNames() {
        LeagueClanRef clan = new LeagueClanRef("survival", 1L, "abc", "Alpha");
        LeaguePointEntry monthly = new LeaguePointEntry(1L, 10L, clan, "Survival", 5, "reason",
                LeagueOperation.ADD_MONTHLY, LocalDateTime.now(), "admin", "server", "op-1");
        LeaguePointEntry season = new LeaguePointEntry(2L, 11L, clan, "Survival", 5, "reason",
                LeagueOperation.ADD_SEASON, LocalDateTime.now(), "admin", "server", "op-1");

        assertEquals("monthly", LeagueAppliedPeriods.formatLabels(
                Collections.singletonList(monthly), "monthly", "season"));
        assertEquals("season", LeagueAppliedPeriods.formatLabels(
                Collections.singletonList(season), "monthly", "season"));
        assertEquals("monthly, season", LeagueAppliedPeriods.formatLabels(
                java.util.Arrays.asList(monthly, season), "monthly", "season"));
    }
}

package net.sacredlabyrinth.phaed.simpleclans.league;

import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TournamentEligibilityTest {

    private static final long DAY = TimeUnit.DAYS.toMillis(1);
    private static final long NOW = 1_800_000_000_000L;

    @Test
    void memberForLongerThanTheMinimumIsEligible() {
        assertTrue(TournamentEligibility.isEligible(NOW - 30 * DAY, NOW, 7));
    }

    @Test
    void recentMemberIsNotEligible() {
        assertFalse(TournamentEligibility.isEligible(NOW - DAY, NOW, 7));
    }

    @Test
    void exactLimitIsEligibleAndOneMillisecondLaterIsNot() {
        assertTrue(TournamentEligibility.isEligible(NOW - 7 * DAY, NOW, 7));
        assertFalse(TournamentEligibility.isEligible(NOW - 7 * DAY + 1, NOW, 7));
    }

    @Test
    void legacyRecordWithoutJoinDateIsEligible() {
        assertTrue(TournamentEligibility.isEligible(0, NOW, 7));
    }

    @Test
    void zeroDaysDisablesTheRule() {
        assertTrue(TournamentEligibility.isEligible(NOW + DAY, NOW, 0));
    }
}

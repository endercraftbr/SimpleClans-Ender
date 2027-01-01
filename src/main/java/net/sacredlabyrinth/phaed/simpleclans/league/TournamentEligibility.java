package net.sacredlabyrinth.phaed.simpleclans.league;

import java.util.concurrent.TimeUnit;

/**
 * Weekly tournament prizes only count for players who were already in their clan before the tournament,
 * so nobody can farm in one clan and hand the points to another on the last day.
 */
public final class TournamentEligibility {

    private TournamentEligibility() {
    }

    /**
     * @param joinDate when the player joined the current clan, 0 for legacy records, which always count
     * @param now      the current time in milliseconds
     * @param minDays  minimum days in the clan, 0 or less disables the rule
     */
    public static boolean isEligible(long joinDate, long now, int minDays) {
        return joinDate <= 0 || minDays <= 0 || joinDate <= now - TimeUnit.DAYS.toMillis(minDays);
    }
}

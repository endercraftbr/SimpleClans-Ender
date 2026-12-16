package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LeaguePointBalanceTest {

    @Test
    public void emptyEntriesReturnEmptyBalances() {
        assertTrue(LeaguePointBalance.computeRunningBalances(Collections.emptyList()).isEmpty());
    }

    @Test
    public void runningBalancesTrackMixedDeltas() {
        List<LeaguePointEntry> entries = Arrays.asList(
                entry(5),
                entry(3),
                entry(-2)
        );

        List<LeaguePointBalance.Snapshot> balances = LeaguePointBalance.computeRunningBalances(entries);

        assertEquals(3, balances.size());
        assertEquals(0, balances.get(0).getBalanceBefore());
        assertEquals(5, balances.get(0).getBalanceAfter());
        assertEquals(5, balances.get(1).getBalanceBefore());
        assertEquals(8, balances.get(1).getBalanceAfter());
        assertEquals(8, balances.get(2).getBalanceBefore());
        assertEquals(6, balances.get(2).getBalanceAfter());
    }

    private LeaguePointEntry entry(int delta) {
        LeagueClanRef clan = new LeagueClanRef("survival", 1L, "abc", "ABC");
        return new LeaguePointEntry(0L, 1L, clan, "Survival", delta, "test",
                delta >= 0 ? LeagueOperation.ADD_MENSAL : LeagueOperation.REMOVE_MENSAL,
                LocalDateTime.of(2026, 7, 1, 12, 0), "admin", "survival", "op-" + delta);
    }
}

package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class LeagueRankingCalculatorTest {

    @Test
    public void sameTagInDifferentGroupsRankIndependently() {
        List<LeaguePointEntry> entries = Arrays.asList(
                entry("survival", 10L, "abc", 10, LocalDateTime.of(2026, 6, 1, 10, 0)),
                entry("oneblock", 10L, "abc", 15, LocalDateTime.of(2026, 6, 1, 9, 0))
        );

        List<LeagueStanding> standings = new LeagueRankingCalculator().rank(entries);

        assertEquals(2, standings.size());
        assertEquals("oneblock", standings.get(0).getClanGroupId());
        assertEquals(15, standings.get(0).getPoints());
        assertEquals("survival", standings.get(1).getClanGroupId());
    }

    @Test
    public void renameKeepsIdentityAndUsesLatestSnapshot() {
        List<LeaguePointEntry> entries = Arrays.asList(
                entry("survival", 10L, "old", 5, LocalDateTime.of(2026, 6, 1, 9, 0)),
                entry("survival", 10L, "new", 5, LocalDateTime.of(2026, 6, 2, 9, 0))
        );

        LeagueStanding standing = new LeagueRankingCalculator().rank(entries).get(0);

        assertEquals("new", standing.getClanTag());
        assertEquals(10, standing.getPoints());
        assertEquals(10L, standing.getClanId());
    }

    @Test
    public void tieBreakerUsesFirstTimeFinalScoreWasReached() {
        List<LeaguePointEntry> entries = Arrays.asList(
                entry("survival", 10L, "abc", 10, LocalDateTime.of(2026, 6, 1, 10, 0)),
                entry("survival", 20L, "xyz", 5, LocalDateTime.of(2026, 6, 1, 9, 0)),
                entry("survival", 20L, "xyz", 5, LocalDateTime.of(2026, 6, 1, 11, 0))
        );

        List<LeagueStanding> standings = new LeagueRankingCalculator().rank(entries);

        assertEquals("abc", standings.get(0).getClanTag());
        assertEquals("xyz", standings.get(1).getClanTag());
        assertEquals(10, standings.get(0).getPoints());
    }

    @Test
    public void finalTieUsesClanIdAscending() {
        List<LeaguePointEntry> entries = Arrays.asList(
                entry("survival", 20L, "xyz", 10, LocalDateTime.of(2026, 6, 1, 10, 0)),
                entry("survival", 10L, "abc", 10, LocalDateTime.of(2026, 6, 1, 10, 0))
        );

        List<LeagueStanding> standings = new LeagueRankingCalculator().rank(entries);

        assertEquals("abc", standings.get(0).getClanTag());
        assertEquals("xyz", standings.get(1).getClanTag());
    }

    private LeaguePointEntry entry(String groupId, long clanId, String clanTag, int delta, LocalDateTime createdAt) {
        LeagueClanRef clan = new LeagueClanRef(groupId, clanId, clanTag, clanTag.toUpperCase());
        return new LeaguePointEntry(0L, 1L, clan, "Survival", delta, "teste",
                delta >= 0 ? LeagueOperation.ADD_MENSAL : LeagueOperation.REMOVE_MENSAL,
                createdAt, "admin", "survival", "op-" + clanId + "-" + createdAt);
    }
}

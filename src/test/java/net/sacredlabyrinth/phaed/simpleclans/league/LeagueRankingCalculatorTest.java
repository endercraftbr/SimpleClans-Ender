package net.sacredlabyrinth.phaed.simpleclans.league;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class LeagueRankingCalculatorTest {

    @Test
    public void tieBreakerUsesFirstTimeFinalScoreWasReached() {
        List<LeaguePointEntry> entries = Arrays.asList(
                entry("abc", 10, LocalDateTime.of(2026, 6, 1, 10, 0)),
                entry("xyz", 5, LocalDateTime.of(2026, 6, 1, 9, 0)),
                entry("xyz", 5, LocalDateTime.of(2026, 6, 1, 11, 0))
        );

        List<LeagueStanding> standings = new LeagueRankingCalculator().rank(entries);

        assertEquals("abc", standings.get(0).getClanTag());
        assertEquals("xyz", standings.get(1).getClanTag());
        assertEquals(10, standings.get(0).getPoints());
    }

    @Test
    public void finalTieUsesClanTagAscending() {
        List<LeaguePointEntry> entries = Arrays.asList(
                entry("xyz", 10, LocalDateTime.of(2026, 6, 1, 10, 0)),
                entry("abc", 10, LocalDateTime.of(2026, 6, 1, 10, 0))
        );

        List<LeagueStanding> standings = new LeagueRankingCalculator().rank(entries);

        assertEquals("abc", standings.get(0).getClanTag());
        assertEquals("xyz", standings.get(1).getClanTag());
    }

    private LeaguePointEntry entry(String clanTag, int delta, LocalDateTime createdAt) {
        return new LeaguePointEntry(0L, 1L, clanTag, clanTag.toUpperCase(),
                delta, "teste", delta >= 0 ? LeagueOperation.ADD : LeagueOperation.REMOVE,
                createdAt, "admin", "survival");
    }
}

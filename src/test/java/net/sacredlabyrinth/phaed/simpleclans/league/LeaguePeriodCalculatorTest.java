package net.sacredlabyrinth.phaed.simpleclans.league;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class LeaguePeriodCalculatorTest {

    @Test
    public void monthlyPeriodUsesConfiguredZone() {
        ZoneId zone = ZoneId.of("America/Sao_Paulo");
        Clock clock = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), zone);

        LeaguePeriodCalculator calculator = new LeaguePeriodCalculator(zone, clock);
        LeaguePeriod period = calculator.currentMonthlyPeriod("Liga Mensal %month%/%year%", "system");

        assertEquals("monthly-2026-06", period.getSlug());
        assertEquals(LocalDateTime.of(2026, 6, 1, 0, 0), period.getStartsAt());
        assertEquals(LocalDateTime.of(2026, 7, 1, 0, 0), period.getEndsAt());
        assertEquals("Liga Mensal 06/2026", period.getDisplayName());
        assertEquals(LeaguePeriodStatus.ACTIVE, period.getStatus());
    }

    @Test
    public void futureSeasonStartsScheduled() {
        ZoneId zone = ZoneId.of("America/Sao_Paulo");
        Clock clock = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), zone);

        LeaguePeriodCalculator calculator = new LeaguePeriodCalculator(zone, clock);
        LeaguePeriod period = calculator.seasonPeriod(
                "verao-2026",
                "Verao 2026",
                LocalDateTime.of(2026, 7, 1, 0, 0),
                LocalDateTime.of(2026, 8, 1, 0, 0),
                "admin");

        assertEquals(LeaguePeriodStatus.SCHEDULED, period.getStatus());
    }

    @Test
    public void currentSeasonStartsActive() {
        ZoneId zone = ZoneId.of("America/Sao_Paulo");
        Clock clock = Clock.fixed(Instant.parse("2026-06-15T12:00:00Z"), zone);

        LeaguePeriodCalculator calculator = new LeaguePeriodCalculator(zone, clock);
        LeaguePeriod period = calculator.seasonPeriod(
                "inverno-2026",
                "Inverno 2026",
                LocalDateTime.of(2026, 6, 1, 0, 0),
                LocalDateTime.of(2026, 7, 1, 0, 0),
                "admin");

        assertEquals(LeaguePeriodStatus.ACTIVE, period.getStatus());
    }
}

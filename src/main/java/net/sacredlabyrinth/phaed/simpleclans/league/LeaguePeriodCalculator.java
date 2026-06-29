package net.sacredlabyrinth.phaed.simpleclans.league;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

public final class LeaguePeriodCalculator {

    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("MM");
    private static final DateTimeFormatter YEAR_FORMAT = DateTimeFormatter.ofPattern("yyyy");
    private final ZoneId zone;
    private final Clock clock;

    public LeaguePeriodCalculator(ZoneId zone, Clock clock) {
        this.zone = zone;
        this.clock = clock;
    }

    public LeaguePeriod currentMonthlyPeriod(String displayNameFormat, String createdBy) {
        LocalDate today = LocalDate.now(clock.withZone(zone));
        LocalDateTime startsAt = startOfMonth(today);
        LocalDateTime endsAt = startOfNextMonth(today);
        return new LeaguePeriod(0L, LeaguePeriodType.MONTHLY, monthlySlug(today),
                formatMonthlyDisplayName(displayNameFormat, today), startsAt, endsAt,
                LeaguePeriodStatus.ACTIVE, null, null, false, LocalDateTime.now(clock.withZone(zone)), createdBy);
    }

    public LeaguePeriod seasonPeriod(String slug, String displayName, LocalDateTime start,
                                     LocalDateTime end, String createdBy) {
        LocalDateTime now = LocalDateTime.now(clock.withZone(zone));
        LeaguePeriodStatus status = start.isAfter(now) ? LeaguePeriodStatus.SCHEDULED : LeaguePeriodStatus.ACTIVE;
        return new LeaguePeriod(0L, LeaguePeriodType.SEASON, slug, displayName, start, end,
                status, null, null, false, now, createdBy);
    }

    public String monthlySlug(LocalDate date) {
        return String.format("monthly-%04d-%02d", date.getYear(), date.getMonthValue());
    }

    public LocalDateTime startOfMonth(LocalDate date) {
        return date.withDayOfMonth(1).atStartOfDay();
    }

    public LocalDateTime startOfNextMonth(LocalDate date) {
        return date.withDayOfMonth(1).plusMonths(1).atStartOfDay();
    }

    private String formatMonthlyDisplayName(String displayNameFormat, LocalDate date) {
        return displayNameFormat
                .replace("%month%", MONTH_FORMAT.format(date))
                .replace("%year%", YEAR_FORMAT.format(date));
    }
}

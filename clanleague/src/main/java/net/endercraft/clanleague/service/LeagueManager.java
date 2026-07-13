package net.endercraft.clanleague.service;

import net.endercraft.clanleague.LeagueRole;
import net.endercraft.clanleague.domain.LeagueException;
import net.endercraft.clanleague.domain.LeaguePeriod;
import net.endercraft.clanleague.domain.LeaguePeriodCalculator;
import net.endercraft.clanleague.domain.LeaguePeriodStatus;
import net.endercraft.clanleague.domain.LeaguePeriodType;
import net.endercraft.clanleague.storage.LeagueStorage;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class LeagueManager {

    private final Logger logger;
    private final LeagueRole role;
    private final LeagueStorage storage;
    private final LeaguePeriodCalculator periodCalculator;
    private final String monthlyDisplayNameFormat;
    private final ZoneId timeZone;
    private final Consumer<String> periodPublisher;

    public LeagueManager(Logger logger, LeagueRole role, LeagueStorage storage,
                         LeaguePeriodCalculator periodCalculator, String monthlyDisplayNameFormat,
                         ZoneId timeZone, Consumer<String> periodPublisher) {
        this.logger = logger;
        this.role = role;
        this.storage = storage;
        this.periodCalculator = periodCalculator;
        this.monthlyDisplayNameFormat = monthlyDisplayNameFormat;
        this.timeZone = timeZone;
        this.periodPublisher = periodPublisher;
    }

    public LeaguePeriod findCurrentMonthly() {
        return storage.findCurrentMonthly(now());
    }

    public LeaguePeriod ensureCurrentMonthlyPeriod() {
        if (role != LeagueRole.CORE) {
            logger.log(Level.WARNING, "ensureCurrentMonthlyPeriod called on NODE role; skipping");
            return findCurrentMonthly();
        }
        LeaguePeriod calculated = periodCalculator.currentMonthlyPeriod(monthlyDisplayNameFormat, "system");
        LeaguePeriod existing = storage.findPeriodBySlug(calculated.getSlug());
        if (existing != null) {
            return existing;
        }
        LeaguePeriod inserted = storage.insertPeriod(calculated);
        publishPeriod(inserted.getSlug());
        return inserted;
    }

    public LeaguePeriod createSeason(String slug, LocalDateTime start, LocalDateTime end,
                                     String displayName, String createdBy) throws LeagueException {
        if (role != LeagueRole.CORE) {
            throw new LeagueException("league.role.forbidden");
        }
        if (!isValidSlug(slug)) {
            throw new LeagueException("league.season.slug.invalid");
        }
        if (storage.findPeriodBySlug(slug) != null) {
            throw new LeagueException("league.season.slug.exists");
        }
        if (start == null || end == null || !end.isAfter(start)) {
            throw new LeagueException("league.season.dates.invalid");
        }
        if (!storage.findOverlappingSeasons(start, end).isEmpty()) {
            throw new LeagueException("league.season.overlaps");
        }

        LeaguePeriod period = periodCalculator.seasonPeriod(slug, displayName, start, end, createdBy);
        LeaguePeriod inserted = storage.insertPeriod(period);
        publishPeriod(inserted.getSlug());
        return inserted;
    }

    public void closePeriod(String slug, String closedBy) throws LeagueException {
        if (role != LeagueRole.CORE) {
            throw new LeagueException("league.role.forbidden");
        }
        LeaguePeriod period = storage.findPeriodBySlug(slug);
        if (period == null) {
            throw new LeagueException("league.period.not.found");
        }
        if (period.getStatus() == LeaguePeriodStatus.CLOSED) {
            throw new LeagueException("league.period.already.closed");
        }
        storage.updatePeriodStatus(period.getId(), LeaguePeriodStatus.CLOSED, now(), closedBy);
        publishPeriod(slug);
    }

    public void promoteScheduledSeasons() {
        if (role != LeagueRole.CORE) {
            return;
        }
        LocalDateTime now = now();
        for (LeaguePeriod period : storage.findScheduledSeasons(now)) {
            storage.updatePeriodStatus(period.getId(), LeaguePeriodStatus.ACTIVE, null, null);
            publishPeriod(period.getSlug());
        }
        for (LeaguePeriod period : storage.findExpiredOpenPeriods(now)) {
            storage.updatePeriodStatus(period.getId(), LeaguePeriodStatus.CLOSED, now, "system");
            publishPeriod(period.getSlug());
        }
    }

    public static ZoneId resolveZone(String timeZoneId) {
        try {
            return ZoneId.of(timeZoneId);
        } catch (Exception ex) {
            return ZoneId.of("America/Sao_Paulo");
        }
    }

    public static LeaguePeriodCalculator createCalculator(String timeZoneId) {
        ZoneId zone = resolveZone(timeZoneId);
        return new LeaguePeriodCalculator(zone, Clock.system(zone));
    }

    private void publishPeriod(String slug) {
        if (periodPublisher != null) {
            periodPublisher.accept(slug);
        }
    }

    private LocalDateTime now() {
        return LocalDateTime.now(timeZone);
    }

    private boolean isValidSlug(String slug) {
        return slug != null && slug.toLowerCase(Locale.ROOT).matches("[a-z0-9][a-z0-9-]{1,63}");
    }
}

package net.sacredlabyrinth.phaed.simpleclans.managers;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.ConfiguredLeagueGroupRegistry;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueException;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriod;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodCalculator;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodStatus;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodType;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePointEntry;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueRankingCalculator;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueReward;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueRewardParser;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueScope;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueStanding;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueStorage;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueGroupRegistry;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsRequest;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsResult;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsStatus;
import org.jetbrains.annotations.Nullable;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.DateTimeException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

public final class LeagueManager {

    private final SimpleClans plugin;
    private final LeagueStorage storage;
    private final LeagueRankingCalculator rankingCalculator;
    private final LeagueGroupRegistry groupRegistry;
    private ZoneId timeZone;
    private boolean enabled;
    private LeaguePeriodCalculator periodCalculator;

    public LeagueManager(SimpleClans plugin, LeagueStorage storage,
                         LeaguePeriodCalculator periodCalculator,
                         LeagueRankingCalculator rankingCalculator,
                         LeagueGroupRegistry groupRegistry) {
        this.plugin = plugin;
        this.storage = storage;
        this.periodCalculator = periodCalculator;
        this.rankingCalculator = rankingCalculator;
        this.groupRegistry = groupRegistry;
        reload();
    }

    public LeagueManager(SimpleClans plugin) {
        this(plugin, new LeagueStorage(plugin.getStorageManager()),
                new LeaguePeriodCalculator(resolveZone(plugin), Clock.system(resolveZone(plugin))),
                new LeagueRankingCalculator(),
                new ConfiguredLeagueGroupRegistry(plugin.getLeagueSettingsManager()));
    }

    public void reload() {
        this.enabled = plugin.getLeagueSettingsManager().isEnabled();
        this.timeZone = resolveZone(plugin);
        this.periodCalculator = new LeaguePeriodCalculator(timeZone, Clock.system(timeZone));
    }

    public boolean isEnabled() {
        return enabled;
    }

    public LeaguePeriod ensureCurrentMonthlyPeriod() {
        if (!enabled) {
            return null;
        }
        LeaguePeriod calculated = periodCalculator.currentMonthlyPeriod(
                plugin.getLeagueSettingsManager().getMonthlyDisplayNameFormat(), "system");
        LeaguePeriod existing = storage.findPeriodBySlug(calculated.getSlug());
        if (existing != null) {
            return existing;
        }
        LeaguePeriod inserted = storage.insertPeriod(calculated);
        publishPeriod(inserted);
        return inserted;
    }

    public LeaguePeriod createSeason(String slug, LocalDateTime start, LocalDateTime end,
                                     String displayName, String createdBy) throws LeagueException {
        ensureEnabled();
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
        publishPeriod(inserted);
        return inserted;
    }

    public void promoteScheduledSeasons() {
        if (!enabled) {
            return;
        }
        LocalDateTime now = now();
        for (LeaguePeriod period : storage.findScheduledSeasons(now)) {
            storage.updatePeriodStatus(period.getId(), LeaguePeriodStatus.ACTIVE, null, null);
            publishPeriod(period);
        }
    }

    public void closeExpiredPeriods() {
        if (!enabled) {
            return;
        }
        LocalDateTime now = now();
        for (LeaguePeriod period : storage.findExpiredOpenPeriods(now)) {
            storage.updatePeriodStatus(period.getId(), LeaguePeriodStatus.CLOSED, now, "system");
            publishPeriod(period);
        }
    }

    public void closeSeason(String slug, String closedBy) throws LeagueException {
        ensureEnabled();
        LeaguePeriod period = storage.findPeriodBySlug(slug);
        if (period == null || period.getType() != LeaguePeriodType.SEASON) {
            throw new LeagueException("league.season.not.found");
        }
        storage.updatePeriodStatus(period.getId(), LeaguePeriodStatus.CLOSED, now(), closedBy);
        publishPeriod(period);
    }

    @Nullable
    public LeaguePeriod findOpenPeriod(LeaguePeriodType type) {
        if (!enabled) {
            return null;
        }
        if (type == LeaguePeriodType.MONTHLY) {
            return ensureCurrentMonthlyPeriod();
        }
        return storage.findActiveSeason(now());
    }

    public LeaguePeriod resolvePeriod(LeaguePeriodType type, String slug) throws LeagueException {
        ensureEnabled();
        if (slug != null && !slug.trim().isEmpty()) {
            LeaguePeriod period = storage.findPeriodBySlug(slug);
            if (period == null || period.getType() != type) {
                throw new LeagueException(type == LeaguePeriodType.SEASON
                        ? "league.season.not.found" : "league.period.not.found");
            }
            return period;
        }
        if (type == LeaguePeriodType.MONTHLY) {
            return ensureCurrentMonthlyPeriod();
        }
        LeaguePeriod activeSeason = storage.findActiveSeason(now());
        if (activeSeason == null) {
            throw new LeagueException("league.season.not.found");
        }
        return activeSeason;
    }

    public LeaguePeriod resolvePeriod(String slug) throws LeagueException {
        ensureEnabled();
        if (slug == null || slug.trim().isEmpty()) {
            throw new LeagueException("league.period.not.found");
        }
        LeaguePeriod period = storage.findPeriodBySlug(slug);
        if (period == null) {
            throw new LeagueException("league.period.not.found");
        }
        return period;
    }

    public List<String> getRecentPeriodSlugs(int limit) {
        List<String> slugs = new ArrayList<>();
        for (LeaguePeriod period : storage.findRecentPeriods(limit)) {
            slugs.add(period.getSlug());
        }
        return slugs;
    }

    public List<LeaguePeriod> getClosedPeriods(LeaguePeriodType type, int limit) {
        return storage.findClosedPeriods(type, limit);
    }

    public List<LeaguePointEntry> addPoints(Clan clan, int points, LeagueScope scope,
                                            String reason, String createdBy) throws LeagueException {
        return writePoints(clan, points, scope, reason, createdBy);
    }

    public List<LeaguePointEntry> removePoints(Clan clan, int points, LeagueScope scope,
                                               String reason, String createdBy) throws LeagueException {
        return writePoints(clan, -points, scope, reason, createdBy);
    }

    public List<LeagueStanding> getStandings(LeaguePeriod period) {
        return rankingCalculator.rank(storage.findPointEntries(period.getId()));
    }

    public List<LeaguePointEntry> getPublicHistory(LeaguePeriod period, String groupId, long clanId) {
        return storage.findPointEntries(period.getId(), groupId, clanId);
    }

    public List<LeaguePointEntry> getAuditEntries(String groupId, long clanId, String periodSlug) {
        return storage.findAuditEntries(groupId, clanId, periodSlug);
    }

    public List<LeagueReward> getRewards(LeaguePeriodType type) {
        LeagueRewardParser parser = new LeagueRewardParser(plugin.getLogger());
        if (type == LeaguePeriodType.MONTHLY) {
            return parser.parseMonthlyRewards(plugin.getLeagueSettingsManager().getConfig());
        }
        return parser.parseSeasonRewards(plugin.getLeagueSettingsManager().getConfig());
    }

    private List<LeaguePointEntry> writePoints(Clan clan, int delta, LeagueScope scope,
                                               String reason, String createdBy) throws LeagueException {
        ensureEnabled();
        if (Math.abs(delta) <= 0) {
            throw new LeagueException("league.points.invalid");
        }
        if (reason == null || reason.trim().isEmpty()) {
            throw new LeagueException("league.reason.required");
        }
        String groupId = plugin.getSyncSettingsManager().getGroupId();
        if (groupId.isEmpty()) {
            throw new LeagueException("league.group.rejected");
        }
        long clanId = clan.getDatabaseId();
        if (clanId <= 0) {
            throw new LeagueException("league.clan.identity.missing");
        }

        LeagueClanRef clanRef = new LeagueClanRef(groupId, clanId, clan.getTag(), clan.getName());
        String canonicalGroupName = groupRegistry.findDisplayName(groupId).orElse(groupId);
        LeaguePointsRequest request = new LeaguePointsRequest(clanRef, delta, scope, reason, createdBy,
                "command:" + plugin.getSyncSettingsManager().getServerId() + ":" + UUID.randomUUID());

        List<LeaguePeriod> periods = resolvePeriods(scope);
        LeaguePointsResult result = storage.applyPointsTransaction(request, periods, canonicalGroupName, getServerName());
        if (result.getStatus() == LeaguePointsStatus.REJECTED) {
            throw new LeagueException(result.getMessageKey() == null ? "league.points.rejected" : result.getMessageKey());
        }
        if (result.getStatus() == LeaguePointsStatus.CONFLICT) {
            throw new LeagueException("league.points.conflict");
        }
        if (result.getStatus() == LeaguePointsStatus.TRANSIENT_FAILURE) {
            throw new LeagueException("league.points.transient");
        }

        if (result.getStatus() == LeaguePointsStatus.APPLIED) {
            for (LeaguePeriod period : periods) {
                int balanceAfter = storage.sumPointsDelta(period.getId(), groupId, clanId);
                notifyClanPointChange(clan, period, delta, balanceAfter, reason);
                publishPointsUpdate(period.getSlug(), groupId, clanId);
            }
        }
        return result.getEntries();
    }

    private void notifyClanPointChange(Clan clan, LeaguePeriod period, int delta,
                                       int balanceAfter, String reason) {
        String deltaSigned = (delta >= 0 ? "+" : "") + delta;
        String message = lang("league.notify.points.changed", deltaSigned, period.getDisplayName(),
                balanceAfter, reason);
        String announcer = lang("league.notify.announcer");
        if (clan.isVerified()) {
            clan.addBb(announcer, message);
        } else {
            clan.clanAnnounce(announcer, message);
            clan.addBb(message);
        }
    }

    private List<LeaguePeriod> resolvePeriods(LeagueScope scope) throws LeagueException {
        List<LeaguePeriod> periods = new ArrayList<>();
        if (scope == LeagueScope.MENSAL || scope == LeagueScope.AMBOS) {
            periods.add(ensureCurrentMonthlyPeriod());
        }
        if (scope == LeagueScope.TEMPORADA || scope == LeagueScope.AMBOS) {
            LeaguePeriod season = storage.findActiveSeason(now());
            if (season == null) {
                if (scope == LeagueScope.TEMPORADA) {
                    throw new LeagueException("league.season.not.found");
                }
            } else {
                periods.add(season);
            }
        }
        return periods;
    }

    private void ensureEnabled() throws LeagueException {
        if (!enabled) {
            throw new LeagueException("league.disabled");
        }
    }

    private void publishPeriod(LeaguePeriod period) {
        if (plugin.getProxyManager() != null) {
            plugin.getProxyManager().sendLeaguePeriodUpdate(period.getSlug());
        }
    }

    private void publishPointsUpdate(String periodSlug, String groupId, long clanId) {
        if (plugin.getProxyManager() != null) {
            plugin.getProxyManager().sendLeaguePointsUpdate(periodSlug, groupId, clanId);
        }
    }

    private String getServerName() {
        return plugin.getSyncSettingsManager().getServerId();
    }

    private LocalDateTime now() {
        return LocalDateTime.now(timeZone);
    }

    private boolean isValidSlug(String slug) {
        return slug != null && slug.toLowerCase(Locale.ROOT).matches("[a-z0-9][a-z0-9-]{1,63}");
    }

    public static ZoneId resolveZone(SimpleClans plugin) {
        try {
            return ZoneId.of(plugin.getLeagueSettingsManager().getTimeZone());
        } catch (DateTimeException ex) {
            return ZoneId.of("America/Sao_Paulo");
        }
    }
}

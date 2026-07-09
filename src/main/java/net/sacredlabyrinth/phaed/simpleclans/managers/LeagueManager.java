package net.sacredlabyrinth.phaed.simpleclans.managers;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueException;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueOperation;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriod;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodCalculator;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodStatus;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodType;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePointEntry;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueRankingCalculator;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueReward;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueRewardLogWriter;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueRewardParser;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueRewardRun;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueRewardRunner;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueScope;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueStanding;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueStorage;
import org.jetbrains.annotations.Nullable;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.DateTimeException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.LEAGUE_ENABLED;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.LEAGUE_AUTO_REWARDS;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.LEAGUE_MONTHLY_DISPLAY_NAME_FORMAT;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.LEAGUE_TIME_ZONE;

public final class LeagueManager {

    private final SimpleClans plugin;
    private final LeagueStorage storage;
    private final LeagueRankingCalculator rankingCalculator;
    private ZoneId timeZone;
    private boolean enabled;
    private LeaguePeriodCalculator periodCalculator;

    public LeagueManager(SimpleClans plugin, LeagueStorage storage,
                         LeaguePeriodCalculator periodCalculator,
                         LeagueRankingCalculator rankingCalculator) {
        this.plugin = plugin;
        this.storage = storage;
        this.periodCalculator = periodCalculator;
        this.rankingCalculator = rankingCalculator;
        reload();
    }

    public LeagueManager(SimpleClans plugin) {
        this(plugin, new LeagueStorage(plugin.getStorageManager()),
                new LeaguePeriodCalculator(resolveZone(plugin), Clock.system(resolveZone(plugin))),
                new LeagueRankingCalculator());
    }

    public void reload() {
        this.enabled = plugin.getSettingsManager().is(LEAGUE_ENABLED);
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
                plugin.getSettingsManager().getString(LEAGUE_MONTHLY_DISPLAY_NAME_FORMAT), "system");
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
            if (plugin.getSettingsManager().is(LEAGUE_AUTO_REWARDS)
                    && plugin.getSyncSettingsManager().isRewardMaster()
                    && !period.isRewardsExecuted()) {
                try {
                    runRewards(period);
                } catch (LeagueException ex) {
                    plugin.getLogger().warning("Unable to run league rewards for " + period.getSlug() + ": " + ex.getMessageKey());
                }
            }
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
        return writePoints(clan, points, scope, reason, createdBy, LeagueOperation.ADD);
    }

    public List<LeaguePointEntry> removePoints(Clan clan, int points, LeagueScope scope,
                                               String reason, String createdBy) throws LeagueException {
        return writePoints(clan, -points, scope, reason, createdBy, LeagueOperation.REMOVE);
    }

    public List<LeagueStanding> getStandings(LeaguePeriod period) {
        return rankingCalculator.rank(storage.findPointEntries(period.getId()));
    }

    public List<LeaguePointEntry> getPublicHistory(LeaguePeriod period, String clanTag) {
        return storage.findPointEntries(period.getId(), clanTag);
    }

    public List<LeaguePointEntry> getAuditEntries(String clanTag, String periodSlug) {
        return storage.findAuditEntries(clanTag, periodSlug);
    }

    public List<LeagueReward> getRewards(LeaguePeriodType type) {
        LeagueRewardParser parser = new LeagueRewardParser(plugin.getLogger());
        if (type == LeaguePeriodType.MONTHLY) {
            return parser.parseMonthlyRewards(plugin.getSettingsManager().getConfig());
        }
        return parser.parseSeasonRewards(plugin.getSettingsManager().getConfig());
    }

    public List<LeagueRewardRun> getRewardRuns(LeaguePeriod period) {
        return storage.findRewardRuns(period.getId());
    }

    public List<LeagueRewardRun> runRewards(LeaguePeriod period) throws LeagueException {
        ensureEnabled();
        LeagueRewardRunner runner = new LeagueRewardRunner(plugin, storage, new LeagueRewardLogWriter(plugin));
        List<LeagueRewardRun> runs = runner.run(period, getStandings(period), getRewards(period.getType()));
        storage.markRewardsExecuted(period.getId());
        publishPeriod(period);
        return runs;
    }

    private List<LeaguePointEntry> writePoints(Clan clan, int delta, LeagueScope scope,
                                               String reason, String createdBy,
                                               LeagueOperation operation) throws LeagueException {
        ensureEnabled();
        if (Math.abs(delta) <= 0) {
            throw new LeagueException("league.points.invalid");
        }
        if (reason == null || reason.trim().isEmpty()) {
            throw new LeagueException("league.reason.required");
        }

        List<LeaguePeriod> periods = resolvePeriods(scope);
        List<LeaguePointEntry> entries = new ArrayList<>();
        for (LeaguePeriod period : periods) {
            int balanceBefore = storage.sumPointsDelta(period.getId(), clan.getTag());
            int balanceAfter = balanceBefore + delta;
            LeaguePointEntry inserted = storage.insertPointEntry(new LeaguePointEntry(0L, period.getId(),
                    clan.getTag(), clan.getName(), delta, reason, operation, now(), createdBy, getServerName()));
            entries.add(inserted);
            notifyClanPointChange(clan, period, delta, balanceAfter, reason);
            if (plugin.getProxyManager() != null) {
                plugin.getProxyManager().sendLeaguePointsUpdate(period.getSlug(), clan.getTag());
            }
        }
        return entries;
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

    private String getServerName() {
        return plugin.getSyncSettingsManager().getServerId();
    }

    private LocalDateTime now() {
        return LocalDateTime.now(timeZone);
    }

    private boolean isValidSlug(String slug) {
        return slug != null && slug.toLowerCase(Locale.ROOT).matches("[a-z0-9][a-z0-9-]{1,63}");
    }

    private static ZoneId resolveZone(SimpleClans plugin) {
        try {
            return ZoneId.of(plugin.getSettingsManager().getString(LEAGUE_TIME_ZONE));
        } catch (DateTimeException ex) {
            return ZoneId.of("America/Sao_Paulo");
        }
    }
}

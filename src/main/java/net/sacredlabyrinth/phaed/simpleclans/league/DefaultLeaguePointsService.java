package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueGroupRegistry;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsRequest;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsResult;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsService;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsStatus;
import net.sacredlabyrinth.phaed.simpleclans.managers.SyncSettingsManager;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class DefaultLeaguePointsService implements LeaguePointsService {

    private final Logger logger;
    private final Executor executor;
    private final LeagueStorage storage;
    private final LeagueGroupRegistry groupRegistry;
    private final SyncSettingsManager syncSettings;
    private final LeagueRole role;
    private final ZoneId timeZone;
    private final Consumer<LeaguePointsUpdate> updatePublisher;
    private final MonthlyPeriodEnsurer monthlyPeriodEnsurer;

    public interface MonthlyPeriodEnsurer {
        LeaguePeriod ensureCurrentMonthlyPeriod();
    }

    public static final class LeaguePointsUpdate {
        private final String periodSlug;
        private final String groupId;
        private final long clanId;

        public LeaguePointsUpdate(String periodSlug, String groupId, long clanId) {
            this.periodSlug = periodSlug;
            this.groupId = groupId;
            this.clanId = clanId;
        }

        public String getPeriodSlug() {
            return periodSlug;
        }

        public String getGroupId() {
            return groupId;
        }

        public long getClanId() {
            return clanId;
        }
    }

    public DefaultLeaguePointsService(SimpleClans plugin, LeagueStorage storage, Executor executor,
                                      LeagueGroupRegistry groupRegistry, MonthlyPeriodEnsurer monthlyPeriodEnsurer,
                                      Consumer<LeaguePointsUpdate> updatePublisher) {
        this.logger = plugin.getLogger();
        this.executor = executor;
        this.storage = storage;
        this.groupRegistry = groupRegistry;
        this.syncSettings = plugin.getSyncSettingsManager();
        this.role = syncSettings.getLeagueRole();
        this.timeZone = ZoneId.of(plugin.getLeagueSettingsManager().getTimeZone());
        this.monthlyPeriodEnsurer = monthlyPeriodEnsurer;
        this.updatePublisher = updatePublisher;
    }

    @Override
    public CompletionStage<LeaguePointsResult> submit(LeaguePointsRequest request) {
        return CompletableFuture.supplyAsync(new java.util.function.Supplier<LeaguePointsResult>() {
            @Override
            public LeaguePointsResult get() {
                return apply(request);
            }
        }, executor);
    }

    LeaguePointsResult apply(LeaguePointsRequest request) {
        try {
            if (role == LeagueRole.NODE && !syncSettings.getGroupId().equals(request.getClan().getGroupId())) {
                return LeaguePointsResult.rejected("league.group.rejected");
            }
            Optional<String> displayName = groupRegistry.findDisplayName(request.getClan().getGroupId());
            if (!displayName.isPresent()) {
                return LeaguePointsResult.rejected("league.group.unknown");
            }
            List<LeaguePeriod> periods = resolvePeriods(request.getScope());
            if (!hasRequiredPeriods(request.getScope(), periods)) {
                return LeaguePointsResult.rejected("league.period.not.found");
            }
            LeaguePointsResult result = storage.applyPointsTransaction(request, periods, displayName.get(),
                    syncSettings.getServerId());
            if (result.getStatus() == LeaguePointsStatus.APPLIED) {
                publishUpdates(periods, request.getClan().getGroupId(), request.getClan().getClanId());
            }
            return result;
        } catch (IllegalStateException ex) {
            logger.log(Level.SEVERE, "League points transaction failed", ex);
            if (isTransient(ex)) {
                return LeaguePointsResult.transientFailure("league.points.transient");
            }
            return LeaguePointsResult.rejected("league.points.rejected");
        }
    }

    private boolean hasRequiredPeriods(LeagueScope scope, List<LeaguePeriod> periods) {
        if (scope == LeagueScope.TEMPORADA) {
            return !periods.isEmpty();
        }
        if (scope == LeagueScope.MENSAL) {
            return !periods.isEmpty();
        }
        return periods.size() == 2;
    }

    private List<LeaguePeriod> resolvePeriods(LeagueScope scope) {
        List<LeaguePeriod> periods = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now(timeZone);
        if (scope == LeagueScope.MENSAL || scope == LeagueScope.AMBOS) {
            LeaguePeriod monthly = role == LeagueRole.CORE
                    ? monthlyPeriodEnsurer.ensureCurrentMonthlyPeriod()
                    : storage.findCurrentMonthly(now);
            if (monthly != null) {
                periods.add(monthly);
            }
        }
        if (scope == LeagueScope.TEMPORADA || scope == LeagueScope.AMBOS) {
            LeaguePeriod season = storage.findActiveSeason(now);
            if (season != null) {
                periods.add(season);
            }
        }
        return periods;
    }

    private void publishUpdates(List<LeaguePeriod> periods, String groupId, long clanId) {
        for (LeaguePeriod period : periods) {
            updatePublisher.accept(new LeaguePointsUpdate(period.getSlug(), groupId, clanId));
        }
    }

    private boolean isTransient(IllegalStateException ex) {
        Throwable cause = ex.getCause();
        return cause instanceof java.sql.SQLException;
    }
}

package net.endercraft.clanleague.service;

import net.endercraft.clanleague.LeagueRole;
import net.endercraft.clanleague.api.LeagueGroupRegistry;
import net.endercraft.clanleague.api.LeaguePointsRequest;
import net.endercraft.clanleague.api.LeaguePointsResult;
import net.endercraft.clanleague.api.LeaguePointsService;
import net.endercraft.clanleague.api.LeaguePointsStatus;
import net.endercraft.clanleague.api.LeagueScope;
import net.endercraft.clanleague.domain.LeaguePeriod;
import net.endercraft.clanleague.storage.LeagueStorage;

import java.sql.SQLException;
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
    private final LeagueRole role;
    private final String configuredGroupId;
    private final String serverId;
    private final ZoneId timeZone;
    private final MonthlyPeriodEnsurer monthlyPeriodEnsurer;
    private final Consumer<LeaguePointsUpdate> updatePublisher;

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

    public DefaultLeaguePointsService(Logger logger, Executor executor, LeagueStorage storage,
                                      LeagueGroupRegistry groupRegistry, LeagueRole role,
                                      String configuredGroupId, String serverId, ZoneId timeZone,
                                      MonthlyPeriodEnsurer monthlyPeriodEnsurer,
                                      Consumer<LeaguePointsUpdate> updatePublisher) {
        this.logger = logger;
        this.executor = executor;
        this.storage = storage;
        this.groupRegistry = groupRegistry;
        this.role = role;
        this.configuredGroupId = configuredGroupId == null ? "" : configuredGroupId;
        this.serverId = serverId;
        this.timeZone = timeZone;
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

    public LeaguePointsResult apply(LeaguePointsRequest request) {
        if (storage == null || groupRegistry == null) {
            return LeaguePointsResult.rejected("league.unavailable");
        }
        try {
            if (role == LeagueRole.NODE && !configuredGroupId.equals(request.getClan().getGroupId())) {
                return LeaguePointsResult.rejected("league.group.forbidden");
            }
            Optional<String> displayName = groupRegistry.findDisplayName(request.getClan().getGroupId());
            if (!displayName.isPresent()) {
                return LeaguePointsResult.rejected("league.group.unknown");
            }
            List<LeaguePeriod> periods = resolvePeriods(request.getScope());
            if (!hasRequiredPeriods(request.getScope(), periods)) {
                return LeaguePointsResult.rejected("league.period.not.found");
            }
            LeaguePointsResult result = storage.applyPoints(request, displayName.get(), periods, serverId);
            if (result.getStatus() == LeaguePointsStatus.APPLIED
                    || result.getStatus() == LeaguePointsStatus.ALREADY_APPLIED) {
                publishUpdates(periods, request.getClan().getGroupId(), request.getClan().getClanId());
            }
            return result;
        } catch (SQLException ex) {
            logger.log(Level.SEVERE, "League points transaction failed", ex);
            return LeaguePointsResult.transientFailure("league.points.transient");
        } catch (IllegalStateException ex) {
            logger.log(Level.SEVERE, "League points transaction failed", ex);
            if (ex.getCause() instanceof SQLException) {
                return LeaguePointsResult.transientFailure("league.points.transient");
            }
            return LeaguePointsResult.rejected("league.points.rejected");
        }
    }

    private boolean hasRequiredPeriods(LeagueScope scope, List<LeaguePeriod> periods) {
        if (scope == LeagueScope.SEASON || scope == LeagueScope.MONTHLY) {
            return !periods.isEmpty();
        }
        return periods.size() == 2;
    }

    private List<LeaguePeriod> resolvePeriods(LeagueScope scope) {
        List<LeaguePeriod> periods = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now(timeZone);
        if (scope == LeagueScope.MONTHLY || scope == LeagueScope.BOTH) {
            LeaguePeriod monthly = role == LeagueRole.CORE
                    ? monthlyPeriodEnsurer.ensureCurrentMonthlyPeriod()
                    : storage.findCurrentMonthly(now);
            if (monthly != null) {
                periods.add(monthly);
            }
        }
        if (scope == LeagueScope.SEASON || scope == LeagueScope.BOTH) {
            LeaguePeriod season = storage.findActiveSeason(now);
            if (season != null) {
                periods.add(season);
            }
        }
        return periods;
    }

    private void publishUpdates(List<LeaguePeriod> periods, String groupId, long clanId) {
        if (updatePublisher == null) {
            return;
        }
        for (LeaguePeriod period : periods) {
            updatePublisher.accept(new LeaguePointsUpdate(period.getSlug(), groupId, clanId));
        }
    }
}

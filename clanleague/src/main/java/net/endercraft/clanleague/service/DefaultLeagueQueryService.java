package net.endercraft.clanleague.service;

import net.endercraft.clanleague.api.LeagueHistoryEntryView;
import net.endercraft.clanleague.api.LeaguePeriodView;
import net.endercraft.clanleague.api.LeagueQueryService;
import net.endercraft.clanleague.api.LeagueStandingView;
import net.endercraft.clanleague.domain.LeaguePeriod;
import net.endercraft.clanleague.domain.LeaguePeriodType;
import net.endercraft.clanleague.domain.LeaguePointEntry;
import net.endercraft.clanleague.domain.LeagueStanding;
import net.endercraft.clanleague.storage.LeagueStorage;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class DefaultLeagueQueryService implements LeagueQueryService {

    private final LeagueStorage storage;
    private final LeagueManager manager;
    private final ConcurrentHashMap<String, List<LeagueStandingView>> rankingCache = new ConcurrentHashMap<>();

    public DefaultLeagueQueryService(LeagueStorage storage, LeagueManager manager) {
        this.storage = storage;
        this.manager = manager;
    }

    public void invalidatePeriod(String periodSlug) {
        if (periodSlug != null) {
            rankingCache.remove(periodSlug);
        }
    }

    public void invalidatePoints(String periodSlug, String groupId, long clanId) {
        invalidatePeriod(periodSlug);
    }

    public void clearCache() {
        rankingCache.clear();
    }

    @Override
    public Optional<LeaguePeriodView> getCurrentMonthly() {
        LeaguePeriod period = manager.findCurrentMonthly();
        return period == null ? Optional.empty() : Optional.of(toView(period));
    }

    @Override
    public Optional<LeaguePeriodView> getActiveSeason() {
        LeaguePeriod period = storage.findActiveSeason();
        return period == null ? Optional.empty() : Optional.of(toView(period));
    }

    @Override
    public Optional<LeaguePeriodView> getPeriodBySlug(String periodSlug) {
        LeaguePeriod period = storage.findPeriodBySlug(periodSlug);
        return period == null ? Optional.empty() : Optional.of(toView(period));
    }

    @Override
    public List<LeaguePeriodView> getClosedPeriods(String periodType, int limit) {
        LeaguePeriodType type;
        try {
            type = LeaguePeriodType.valueOf(periodType.trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return Collections.emptyList();
        }
        List<LeaguePeriodView> periods = new ArrayList<>();
        for (LeaguePeriod period : storage.findClosedPeriods(type, limit)) {
            periods.add(toView(period));
        }
        return periods;
    }

    @Override
    public List<LeagueStandingView> getRanking(String periodSlug, int limit) {
        List<LeagueStandingView> cached = rankingCache.get(periodSlug);
        if (cached != null) {
            return slice(cached, limit);
        }
        LeaguePeriod period = storage.findPeriodBySlug(periodSlug);
        if (period == null) {
            return Collections.emptyList();
        }
        List<LeagueStandingView> ranking = new ArrayList<>();
        for (LeagueStanding standing : storage.loadStandings(period.getId())) {
            ranking.add(toView(standing));
        }
        rankingCache.put(periodSlug, Collections.unmodifiableList(ranking));
        return slice(ranking, limit);
    }

    @Override
    public List<LeagueHistoryEntryView> getHistory(String groupId, long clanId, String periodSlug, int limit) {
        LeaguePeriod period = storage.findPeriodBySlug(periodSlug);
        if (period == null) {
            return Collections.emptyList();
        }
        List<LeagueHistoryEntryView> history = new ArrayList<>();
        for (LeaguePointEntry entry : storage.loadHistory(period.getId(), groupId, clanId, limit)) {
            history.add(new LeagueHistoryEntryView(entry.getId(), entry.getPointsDelta(), entry.getReason(),
                    entry.getOperation().name(), entry.getCreatedAt(), entry.getCreatedBy(), entry.getServerName()));
        }
        return history;
    }

    @Override
    public Optional<LeagueStandingView> getStanding(String groupId, long clanId, String periodSlug) {
        for (LeagueStandingView standing : getRanking(periodSlug, Integer.MAX_VALUE)) {
            if (standing.getGroupId().equals(groupId) && standing.getClanId() == clanId) {
                return Optional.of(standing);
            }
        }
        return Optional.empty();
    }

    private List<LeagueStandingView> slice(List<LeagueStandingView> ranking, int limit) {
        if (limit <= 0 || limit >= ranking.size()) {
            return ranking;
        }
        return ranking.subList(0, limit);
    }

    private LeaguePeriodView toView(LeaguePeriod period) {
        return new LeaguePeriodView(period.getId(), period.getSlug(), period.getDisplayName(),
                period.getStatus().name(), period.getStartsAt(), period.getEndsAt(),
                period.getType().name(), period.getClosedAt());
    }

    private LeagueStandingView toView(LeagueStanding standing) {
        return new LeagueStandingView(standing.getPosition(), standing.getClanGroupId(), standing.getClanId(),
                standing.getClanTag(), standing.getClanNameSnapshot(), standing.getGroupDisplayNameSnapshot(),
                standing.getPoints(), standing.getTieBreakerAt(), standing.getEntryCount());
    }
}

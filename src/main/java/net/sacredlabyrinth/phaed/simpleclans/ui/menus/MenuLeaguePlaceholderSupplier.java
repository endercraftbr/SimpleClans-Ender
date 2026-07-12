package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.endercraft.clanleague.api.LeaguePeriodView;
import net.endercraft.clanleague.api.LeagueQueryService;
import net.endercraft.clanleague.api.LeagueStandingView;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.league.ClanLeagueHook;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueDateFormat;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public final class MenuLeaguePlaceholderSupplier {

    private static final long CACHE_TTL_MILLIS = 10_000L;
    private static final ConcurrentHashMap<String, CachedSnapshot> CACHE = new ConcurrentHashMap<>();

    private MenuLeaguePlaceholderSupplier() {
    }

    public static void populate(@NotNull MenuContext context, @NotNull ClanLeagueHook hook,
                                @Nullable Clan clan, @NotNull String noneFallback) {
        LeagueQueryService queries = hook.queries();
        if (queries == null) {
            return;
        }
        populateType(context, queries, clan, noneFallback, hook.localGroupId(), "monthly",
                queries.getCurrentMonthly());
        populateType(context, queries, clan, noneFallback, hook.localGroupId(), "season",
                queries.getActiveSeason());
    }

    private static void populateType(@NotNull MenuContext context, @NotNull LeagueQueryService queries,
                                     @Nullable Clan clan, @NotNull String noneFallback,
                                     @Nullable String viewerGroupId, @NotNull String typeKey,
                                     @NotNull Optional<LeaguePeriodView> periodOptional) {
        String prefix = "league_" + typeKey + "_";
        if (!periodOptional.isPresent()) {
            putUnavailable(context, prefix, noneFallback);
            return;
        }
        LeaguePeriodView period = periodOptional.get();
        List<LeagueStandingView> standings = cachedRanking(queries, period.getSlug());
        context.putPlaceholder(prefix + "period_name", period.getDisplayName());
        context.putPlaceholder(prefix + "starts_at", LeagueDateFormat.formatDisplay(period.getStartsAt()));
        context.putPlaceholder(prefix + "ends_at", LeagueDateFormat.formatDisplay(period.getEndsAt()));
        context.putPlaceholder(prefix + "participants", String.valueOf(standings.size()));

        if (standings.isEmpty()) {
            context.putPlaceholder(prefix + "leader_name", noneFallback);
            context.putPlaceholder(prefix + "leader_tag", noneFallback);
        } else {
            LeagueStandingView leader = standings.get(0);
            context.putPlaceholder(prefix + "leader_name", leader.getClanNameSnapshot());
            context.putPlaceholder(prefix + "leader_tag", leader.getClanTagSnapshot());
        }

        LeagueStandingView viewerStanding = findStanding(standings, clan, viewerGroupId);
        if (viewerStanding == null) {
            context.putPlaceholder(prefix + "position", noneFallback);
            context.putPlaceholder(prefix + "points", "0");
        } else {
            context.putPlaceholder(prefix + "position", String.valueOf(viewerStanding.getPosition()));
            context.putPlaceholder(prefix + "points", String.valueOf(viewerStanding.getPoints()));
        }
    }

    @NotNull
    private static List<LeagueStandingView> cachedRanking(@NotNull LeagueQueryService queries, @NotNull String slug) {
        long now = System.currentTimeMillis();
        CachedSnapshot cached = CACHE.get(slug);
        if (cached != null && now - cached.loadedAt <= CACHE_TTL_MILLIS) {
            return cached.standings;
        }
        List<LeagueStandingView> standings = queries.getRanking(slug, Integer.MAX_VALUE);
        CACHE.put(slug, new CachedSnapshot(now, standings));
        return standings;
    }

    @Nullable
    private static LeagueStandingView findStanding(@NotNull List<LeagueStandingView> standings, @Nullable Clan clan,
                                                   @Nullable String viewerGroupId) {
        if (clan == null || viewerGroupId == null || viewerGroupId.isEmpty() || clan.getDatabaseId() <= 0) {
            return null;
        }
        for (LeagueStandingView standing : standings) {
            if (standing.getGroupId().equals(viewerGroupId)
                    && standing.getClanId() == clan.getDatabaseId()) {
                return standing;
            }
        }
        return null;
    }

    private static void putUnavailable(@NotNull MenuContext context, @NotNull String prefix,
                                       @NotNull String noneFallback) {
        context.putPlaceholder(prefix + "period_name", noneFallback);
        context.putPlaceholder(prefix + "starts_at", noneFallback);
        context.putPlaceholder(prefix + "ends_at", noneFallback);
        context.putPlaceholder(prefix + "participants", "0");
        context.putPlaceholder(prefix + "leader_name", noneFallback);
        context.putPlaceholder(prefix + "leader_tag", noneFallback);
        context.putPlaceholder(prefix + "position", noneFallback);
        context.putPlaceholder(prefix + "points", "0");
    }

    private static final class CachedSnapshot {
        private final long loadedAt;
        private final List<LeagueStandingView> standings;

        private CachedSnapshot(long loadedAt, List<LeagueStandingView> standings) {
            this.loadedAt = loadedAt;
            this.standings = standings;
        }
    }
}

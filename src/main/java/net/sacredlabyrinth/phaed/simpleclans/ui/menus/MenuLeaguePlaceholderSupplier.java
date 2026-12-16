package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueDateFormat;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriod;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodType;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueStanding;
import net.sacredlabyrinth.phaed.simpleclans.managers.LeagueManager;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

public final class MenuLeaguePlaceholderSupplier {

    private MenuLeaguePlaceholderSupplier() {
    }

    public static void populate(@NotNull MenuContext context, @NotNull LeagueManager leagueManager,
                                @Nullable Clan clan, @NotNull String noneFallback,
                                @Nullable String viewerGroupId) {
        for (LeaguePeriodType type : LeaguePeriodType.values()) {
            populateType(context, leagueManager, clan, noneFallback, viewerGroupId, type);
        }
    }

    private static void populateType(@NotNull MenuContext context, @NotNull LeagueManager leagueManager,
                                     @Nullable Clan clan, @NotNull String noneFallback,
                                     @Nullable String viewerGroupId, @NotNull LeaguePeriodType type) {
        String prefix = "league_" + type.name().toLowerCase(Locale.ROOT) + "_";
        LeaguePeriod period = leagueManager.findOpenPeriod(type);
        if (period == null) {
            putUnavailable(context, prefix, noneFallback);
            return;
        }

        List<LeagueStanding> standings = leagueManager.getStandings(period);
        context.putPlaceholder(prefix + "period_name", period.getDisplayName());
        context.putPlaceholder(prefix + "starts_at", LeagueDateFormat.formatDisplay(period.getStartsAt()));
        context.putPlaceholder(prefix + "ends_at", LeagueDateFormat.formatDisplay(period.getEndsAt()));
        context.putPlaceholder(prefix + "participants", String.valueOf(standings.size()));

        if (standings.isEmpty()) {
            context.putPlaceholder(prefix + "leader_name", noneFallback);
            context.putPlaceholder(prefix + "leader_tag", noneFallback);
        } else {
            LeagueStanding leader = standings.get(0);
            context.putPlaceholder(prefix + "leader_name", leader.getClanNameSnapshot());
            context.putPlaceholder(prefix + "leader_tag", leader.getClanTag());
        }

        LeagueStanding viewerStanding = findStanding(standings, clan, viewerGroupId);
        if (viewerStanding == null) {
            context.putPlaceholder(prefix + "position", noneFallback);
            context.putPlaceholder(prefix + "points", "0");
        } else {
            context.putPlaceholder(prefix + "position", String.valueOf(viewerStanding.getPosition()));
            context.putPlaceholder(prefix + "points", String.valueOf(viewerStanding.getPoints()));
        }
    }

    @Nullable
    private static LeagueStanding findStanding(@NotNull List<LeagueStanding> standings, @Nullable Clan clan,
                                               @Nullable String viewerGroupId) {
        if (clan == null || viewerGroupId == null || viewerGroupId.isEmpty() || clan.getDatabaseId() <= 0) {
            return null;
        }
        for (LeagueStanding standing : standings) {
            if (standing.getClanGroupId().equals(viewerGroupId)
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
}

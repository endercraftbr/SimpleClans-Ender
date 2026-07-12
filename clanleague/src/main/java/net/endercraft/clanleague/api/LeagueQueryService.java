package net.endercraft.clanleague.api;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface LeagueQueryService {

    Optional<LeaguePeriodView> getCurrentMonthly();

    Optional<LeaguePeriodView> getActiveSeason();

    List<LeagueStandingView> getRanking(String periodSlug, int limit);

    List<LeagueHistoryEntryView> getHistory(String groupId, long clanId, String periodSlug, int limit);

    Optional<LeagueStandingView> getStanding(String groupId, long clanId, String periodSlug);
}

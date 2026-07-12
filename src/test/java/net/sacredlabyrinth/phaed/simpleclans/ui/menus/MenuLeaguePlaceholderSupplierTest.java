package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.endercraft.clanleague.api.LeaguePeriodView;
import net.endercraft.clanleague.api.LeagueQueryService;
import net.endercraft.clanleague.api.LeagueStandingView;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.league.ClanLeagueHook;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MenuLeaguePlaceholderSupplierTest {

    private static final String NONE = "Nenhum";

    @BeforeEach
    void clearCache() throws Exception {
        Field cacheField = MenuLeaguePlaceholderSupplier.class.getDeclaredField("CACHE");
        cacheField.setAccessible(true);
        ((Map<?, ?>) cacheField.get(null)).clear();
    }

    @Test
    void populatesMonthlyStandingsForViewerClan() {
        LeagueQueryService queries = mock(LeagueQueryService.class);
        ClanLeagueHook hook = mock(ClanLeagueHook.class);
        when(hook.isAvailable()).thenReturn(true);
        when(hook.queries()).thenReturn(queries);
        when(hook.localGroupId()).thenReturn("survival");

        Clan clan = mock(Clan.class);
        when(clan.getDatabaseId()).thenReturn(2L);
        LeaguePeriodView period = monthlyPeriod();
        List<LeagueStandingView> standings = Arrays.asList(
                standing(1, 1L, "alpha", "Alpha Clan", 120),
                standing(2, 2L, "mine", "Mine Clan", 80)
        );
        when(queries.getCurrentMonthly()).thenReturn(Optional.of(period));
        when(queries.getActiveSeason()).thenReturn(Optional.empty());
        when(queries.getRanking(eq("monthly-2026-07"), anyInt())).thenReturn(standings);

        Map<String, String> placeholders = populate(clan, hook);

        assertEquals("Liga Mensal 07/2026", placeholders.get("league_monthly_period_name"));
        assertEquals("00:00 - 01/07/2026", placeholders.get("league_monthly_starts_at"));
        assertEquals("00:00 - 01/08/2026", placeholders.get("league_monthly_ends_at"));
        assertEquals("2", placeholders.get("league_monthly_participants"));
        assertEquals("Alpha Clan", placeholders.get("league_monthly_leader_name"));
        assertEquals("alpha", placeholders.get("league_monthly_leader_tag"));
        assertEquals("2", placeholders.get("league_monthly_position"));
        assertEquals("80", placeholders.get("league_monthly_points"));
        assertEquals(NONE, placeholders.get("league_season_period_name"));
        assertEquals("0", placeholders.get("league_season_participants"));
    }

    @Test
    void usesFallbackWhenViewerClanHasNoPoints() {
        LeagueQueryService queries = mock(LeagueQueryService.class);
        ClanLeagueHook hook = mock(ClanLeagueHook.class);
        when(hook.isAvailable()).thenReturn(true);
        when(hook.queries()).thenReturn(queries);
        when(hook.localGroupId()).thenReturn("survival");

        Clan clan = mock(Clan.class);
        when(clan.getDatabaseId()).thenReturn(2L);
        LeaguePeriodView period = monthlyPeriod();
        when(queries.getCurrentMonthly()).thenReturn(Optional.of(period));
        when(queries.getActiveSeason()).thenReturn(Optional.empty());
        when(queries.getRanking(eq("monthly-2026-07"), anyInt())).thenReturn(Collections.singletonList(
                standing(1, 1L, "alpha", "Alpha Clan", 120)
        ));

        Map<String, String> placeholders = populate(clan, hook);

        assertEquals(NONE, placeholders.get("league_monthly_position"));
        assertEquals("0", placeholders.get("league_monthly_points"));
    }

    @Test
    void usesFallbackWhenSeasonIsInactive() {
        LeagueQueryService queries = mock(LeagueQueryService.class);
        ClanLeagueHook hook = mock(ClanLeagueHook.class);
        when(hook.isAvailable()).thenReturn(true);
        when(hook.queries()).thenReturn(queries);
        when(hook.localGroupId()).thenReturn("survival");

        LeaguePeriodView period = monthlyPeriod();
        when(queries.getCurrentMonthly()).thenReturn(Optional.of(period));
        when(queries.getActiveSeason()).thenReturn(Optional.empty());
        when(queries.getRanking(eq("monthly-2026-07"), anyInt())).thenReturn(Collections.emptyList());

        Map<String, String> placeholders = populate(null, hook);

        assertEquals(NONE, placeholders.get("league_season_period_name"));
        assertEquals(NONE, placeholders.get("league_season_starts_at"));
        assertEquals(NONE, placeholders.get("league_season_ends_at"));
        assertEquals("0", placeholders.get("league_season_participants"));
        assertEquals(NONE, placeholders.get("league_season_leader_name"));
        assertEquals(NONE, placeholders.get("league_season_position"));
        assertEquals("0", placeholders.get("league_season_points"));
    }

    private static Map<String, String> populate(Clan clan, ClanLeagueHook hook) {
        MenuContext context = new MenuContext(mock(Player.class));
        MenuLeaguePlaceholderSupplier.populate(context, hook, clan, NONE);
        return context.placeholders();
    }

    private static LeaguePeriodView monthlyPeriod() {
        return new LeaguePeriodView(1L, "monthly-2026-07", "Liga Mensal 07/2026", "ACTIVE",
                LocalDateTime.of(2026, 7, 1, 0, 0),
                LocalDateTime.of(2026, 8, 1, 0, 0),
                "MONTHLY", null);
    }

    private static LeagueStandingView standing(int position, long clanId, String tag, String name, int points) {
        return new LeagueStandingView(position, "survival", clanId, tag, name, "Survival", points,
                LocalDateTime.of(2026, 7, 1, 12, 0));
    }
}

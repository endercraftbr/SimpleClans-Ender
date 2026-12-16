package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriod;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodStatus;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodType;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueStanding;
import net.sacredlabyrinth.phaed.simpleclans.managers.LeagueManager;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MenuLeaguePlaceholderSupplierTest {

    private static final String NONE = "Nenhum";

    @Test
    void populatesMonthlyStandingsForViewerClan() {
        LeagueManager leagueManager = mock(LeagueManager.class);
        Clan clan = mock(Clan.class);
        when(clan.getTag()).thenReturn("mine");
        when(clan.getDatabaseId()).thenReturn(2L);
        LeaguePeriod period = monthlyPeriod();
        List<LeagueStanding> standings = Arrays.asList(
                standing(1, 1L, "alpha", "Alpha Clan", 120),
                standing(2, 2L, "mine", "Mine Clan", 80)
        );
        when(leagueManager.findOpenPeriod(LeaguePeriodType.MONTHLY)).thenReturn(period);
        when(leagueManager.findOpenPeriod(LeaguePeriodType.SEASON)).thenReturn(null);
        when(leagueManager.getStandings(period)).thenReturn(standings);

        Map<String, String> placeholders = populate(clan, leagueManager);

        assertEquals("Liga Mensal 07/2026", placeholders.get("league_monthly_period_name"));
        assertEquals("01/07/2026 00:00", placeholders.get("league_monthly_starts_at"));
        assertEquals("01/08/2026 00:00", placeholders.get("league_monthly_ends_at"));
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
        LeagueManager leagueManager = mock(LeagueManager.class);
        Clan clan = mock(Clan.class);
        when(clan.getTag()).thenReturn("mine");
        when(clan.getDatabaseId()).thenReturn(2L);
        LeaguePeriod period = monthlyPeriod();
        when(leagueManager.findOpenPeriod(LeaguePeriodType.MONTHLY)).thenReturn(period);
        when(leagueManager.findOpenPeriod(LeaguePeriodType.SEASON)).thenReturn(null);
        when(leagueManager.getStandings(period)).thenReturn(Collections.singletonList(
                standing(1, 1L, "alpha", "Alpha Clan", 120)
        ));

        Map<String, String> placeholders = populate(clan, leagueManager);

        assertEquals(NONE, placeholders.get("league_monthly_position"));
        assertEquals("0", placeholders.get("league_monthly_points"));
    }

    @Test
    void usesFallbackWhenSeasonIsInactive() {
        LeagueManager leagueManager = mock(LeagueManager.class);
        LeaguePeriod period = monthlyPeriod();
        when(leagueManager.findOpenPeriod(LeaguePeriodType.MONTHLY)).thenReturn(period);
        when(leagueManager.findOpenPeriod(LeaguePeriodType.SEASON)).thenReturn(null);
        when(leagueManager.getStandings(period)).thenReturn(Collections.emptyList());

        Map<String, String> placeholders = populate(null, leagueManager);

        assertEquals(NONE, placeholders.get("league_season_period_name"));
        assertEquals(NONE, placeholders.get("league_season_starts_at"));
        assertEquals(NONE, placeholders.get("league_season_ends_at"));
        assertEquals("0", placeholders.get("league_season_participants"));
        assertEquals(NONE, placeholders.get("league_season_leader_name"));
        assertEquals(NONE, placeholders.get("league_season_position"));
        assertEquals("0", placeholders.get("league_season_points"));
    }

    @Test
    void usesFallbackWhenLeagueIsDisabled() {
        LeagueManager leagueManager = mock(LeagueManager.class);
        when(leagueManager.findOpenPeriod(LeaguePeriodType.MONTHLY)).thenReturn(null);
        when(leagueManager.findOpenPeriod(LeaguePeriodType.SEASON)).thenReturn(null);

        Map<String, String> placeholders = populate(null, leagueManager);

        assertEquals(NONE, placeholders.get("league_monthly_period_name"));
        assertEquals("0", placeholders.get("league_monthly_participants"));
        assertEquals(NONE, placeholders.get("league_monthly_position"));
        assertEquals("0", placeholders.get("league_monthly_points"));
    }

    private static Map<String, String> populate(Clan clan, LeagueManager leagueManager) {
        MenuContext context = new MenuContext(mock(Player.class));
        MenuLeaguePlaceholderSupplier.populate(context, leagueManager, clan, NONE, "survival");
        return context.placeholders();
    }

    private static LeaguePeriod monthlyPeriod() {
        return new LeaguePeriod(1L, LeaguePeriodType.MONTHLY, "monthly-2026-07", "Liga Mensal 07/2026",
                LocalDateTime.of(2026, 7, 1, 0, 0),
                LocalDateTime.of(2026, 8, 1, 0, 0),
                LeaguePeriodStatus.ACTIVE, null, null,
                LocalDateTime.of(2026, 7, 1, 0, 0), "system");
    }

    private static LeagueStanding standing(int position, long clanId, String tag, String name, int points) {
        LeagueClanRef clan = new LeagueClanRef("survival", clanId, tag, name);
        return new LeagueStanding(position, 1L, clan, "Survival", points,
                LocalDateTime.of(2026, 7, 1, 12, 0), 1);
    }
}

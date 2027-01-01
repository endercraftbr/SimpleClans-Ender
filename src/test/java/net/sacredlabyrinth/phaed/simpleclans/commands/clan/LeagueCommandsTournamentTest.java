package net.sacredlabyrinth.phaed.simpleclans.commands.clan;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.ClanLeagueHook;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.proxy.ProxyManager;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.LongConsumer;
import java.util.logging.Logger;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.TOURNAMENT_MIN_MEMBERSHIP_DAYS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Points reach the clan through {@link ClanManager#ensureDatabaseIdAsync}, so that call stands for "credited".
 * Messages are asserted by their language keys.
 */
class LeagueCommandsTournamentTest {

    private static final long DAY = TimeUnit.DAYS.toMillis(1);

    private final LeagueCommands commands = new LeagueCommands();
    private final CommandSender sender = mock(CommandSender.class);
    private final ClanManager clanManager = mock(ClanManager.class);
    private final ProxyManager proxyManager = mock(ProxyManager.class);
    private final Logger logger = mock(Logger.class);
    private final Clan clan = new Clan();
    private MockedStatic<SimpleClans> simpleClansStatic;

    @BeforeEach
    void setUp() throws Exception {
        SimpleClans plugin = mock(SimpleClans.class);
        SettingsManager settings = mock(SettingsManager.class);
        ClanLeagueHook hook = mock(ClanLeagueHook.class);
        when(hook.isAvailable()).thenReturn(true);
        when(plugin.getClanLeagueHook()).thenReturn(hook);
        when(plugin.getSettingsManager()).thenReturn(settings);
        when(plugin.getProxyManager()).thenReturn(proxyManager);
        when(plugin.getLogger()).thenReturn(logger);
        when(settings.getInt(TOURNAMENT_MIN_MEMBERSHIP_DAYS)).thenReturn(7);
        simpleClansStatic = Mockito.mockStatic(SimpleClans.class,
                call -> call.getMethod().getReturnType() == String.class ? call.getArgument(0) : null);
        simpleClansStatic.when(SimpleClans::getInstance).thenReturn(plugin);
        inject("plugin", plugin);
        inject("clanManager", clanManager);
        clan.setTag("nox");
    }

    @AfterEach
    void tearDown() {
        simpleClansStatic.close();
    }

    @Test
    void creditsAMemberWhoJoinedBeforeTheMinimum() {
        player(clan, System.currentTimeMillis() - 8 * DAY);

        tournament();

        verifyCredited();
        verifyNoInteractions(proxyManager);
    }

    @Test
    void refusesARecentMemberLogsAndWarnsThePlayer() {
        player(clan, System.currentTimeMillis() - DAY);

        tournament();

        verifyNotCredited();
        verify(sender).sendMessage(contains("league.tournament.too.recent"));
        verify(logger).info(contains("player=Steve"));
        verify(proxyManager).sendMessage(eq("Steve"), contains("league.tournament.too.recent.player"));
    }

    @Test
    void creditsALegacyRecordWithoutJoinDate() {
        player(clan, 0);

        tournament();

        verifyCredited();
    }

    @Test
    void creditsNobodyWhenThePlayerHasNoClan() {
        player(null, 0);

        tournament();

        verifyNotCredited();
        verify(sender).sendMessage(contains("player.not.a.member.of.any.clan"));
    }

    @Test
    void invalidScopeIsReportedBeforeTheMembershipRule() {
        player(clan, System.currentTimeMillis());

        commands.addTournamentPoints(sender, "Steve", 5, "WEEKLY", new String[]{"prize"});

        verify(sender).sendMessage(contains("league.points.invalid"));
        verifyNoInteractions(proxyManager, logger);
    }

    @Test
    void manualAddPointsPlayerIgnoresTheRule() {
        player(clan, System.currentTimeMillis());

        commands.addPointsByPlayer(sender, "Steve", 5, "BOTH", new String[]{"prize"});

        verifyCredited();
    }

    private void tournament() {
        commands.addTournamentPoints(sender, "Steve", 5, "BOTH", new String[]{"weekly", "prize"});
    }

    private void verifyCredited() {
        verify(clanManager).ensureDatabaseIdAsync(eq(clan), any(LongConsumer.class));
    }

    private void verifyNotCredited() {
        verify(clanManager, never()).ensureDatabaseIdAsync(any(), any());
    }

    private void player(Clan playerClan, long joinDate) {
        ClanPlayer cp = new ClanPlayer();
        cp.setUniqueId(UUID.randomUUID());
        cp.setName("Steve");
        cp.setClan(playerClan);
        cp.setJoinDate(joinDate);
        when(clanManager.getClanPlayer("Steve")).thenReturn(cp);
    }

    private void inject(String name, Object value) throws Exception {
        Field field = LeagueCommands.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(commands, value);
    }
}

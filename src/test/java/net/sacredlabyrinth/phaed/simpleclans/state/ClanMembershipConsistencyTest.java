package net.sacredlabyrinth.phaed.simpleclans.state;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.events.PlayerKickedClanEvent;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.PermissionsManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.TimeUnit;
import java.util.logging.Logger;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.REQUIRE_VERIFICATION;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClanMembershipConsistencyTest {

    private static final String GROUP_ID = "survival";

    private Connection connection;
    private JdbcClanStateRepository repository;
    private ClanManager manager;
    private ClanManager manager2;
    private ClanManager manager3;
    private ClanStateProjection projection;
    private BukkitClanStateProjection projection2;
    private BukkitClanStateProjection projection3;
    private DefaultClanStateService service;
    private MockedStatic<SimpleClans> simpleClansStatic;
    private MockedStatic<Bukkit> bukkitStatic;
    private SimpleClans plugin;
    private PermissionsManager permissionsManager;
    private PluginManager pluginManager;
    private Executor jdbcExecutor;
    private Executor mainExecutor;

    @BeforeEach
    void setUp() throws Exception {
        plugin = mock(SimpleClans.class);
        SettingsManager settings = mock(SettingsManager.class);
        permissionsManager = mock(PermissionsManager.class);
        pluginManager = mock(PluginManager.class);
        Server server = mock(Server.class);
        Logger logger = mock(Logger.class);

        when(plugin.getSettingsManager()).thenReturn(settings);
        when(plugin.getPermissionsManager()).thenReturn(permissionsManager);
        when(plugin.getServer()).thenReturn(server);
        when(plugin.getLogger()).thenReturn(logger);
        when(settings.is(REQUIRE_VERIFICATION)).thenReturn(false);

        simpleClansStatic = Mockito.mockStatic(SimpleClans.class);
        simpleClansStatic.when(SimpleClans::getInstance).thenReturn(plugin);

        bukkitStatic = Mockito.mockStatic(Bukkit.class);
        bukkitStatic.when(Bukkit::getPluginManager).thenReturn(pluginManager);

        Class.forName("org.sqlite.JDBC");
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        createSchema(connection);
        repository = new JdbcClanStateRepository(() -> connection, "sc_", GROUP_ID, false);

        manager = new ClanManager();
        manager2 = new ClanManager();
        manager3 = new ClanManager();
        when(plugin.getClanManager()).thenReturn(manager);

        mainExecutor = Runnable::run;
        jdbcExecutor = ForkJoinPool.commonPool();
        projection = new BukkitClanStateProjection(manager);
        projection2 = new BukkitClanStateProjection(manager2);
        projection3 = new BukkitClanStateProjection(manager3);
        ClanStateCoordinator coordinator = new LocalClanStateCoordinator(
                repository, projection, jdbcExecutor, mainExecutor);
        service = new DefaultClanStateService(repository, coordinator, jdbcExecutor);
        when(plugin.getClanStateService()).thenReturn(service);
        when(plugin.getClanStateRuntime()).thenReturn(null);
    }

    @AfterEach
    void tearDown() throws Exception {
        bukkitStatic.close();
        simpleClansStatic.close();
        connection.close();
    }

    @Test
    void removePlayerFromClan_rejected_doesNotFireEvent() throws Exception {
        UUID leader = UUID.randomUUID();
        UUID recruit = UUID.randomUUID();
        seedClanWithRecruit(leader, recruit);

        manager.recordVersion(StateAggregate.clan(1L), 1L);
        Clan clan = manager.getClan("TENK");

        assertFalse(clan.removePlayerFromClan(recruit));
        assertTrue(clan.isMember(recruit));
        verify(pluginManager, never()).callEvent(any(PlayerKickedClanEvent.class));
        verify(permissionsManager, never()).removeClanPermissions(any(ClanPlayer.class));
    }

    @Test
    void removePlayerFromClan_applied_removesFromRoster() throws Exception {
        UUID leader = UUID.randomUUID();
        UUID recruit = UUID.randomUUID();
        seedClanWithRecruit(leader, recruit);

        Clan clan = manager.getClan("TENK");
        assertTrue(clan.removePlayerFromClan(recruit));
        assertFalse(clan.isMember(recruit));
        ClanPlayer removed = manager.getAnyClanPlayer(recruit);
        assertNotNull(removed);
        assertNull(removed.getClan());
        verify(pluginManager).callEvent(any(PlayerKickedClanEvent.class));
        verify(permissionsManager).removeClanPermissions(any(ClanPlayer.class));
    }

    @Test
    void kick_afterBbVersionSkew_reorderedSucceeds() throws Exception {
        UUID leader = UUID.randomUUID();
        UUID recruit = UUID.randomUUID();
        seedClanWithRecruit(leader, recruit);

        Clan clan = manager.getClan("TENK");
        clan.addBbWithoutSaving("kick notice");

        StateMutationResult bbResult = service.updateClan(new ClanStateMutations.UpdateClanMutation(
                1L, 2L, ClanStateSnapshotFactory.fromClan(clan, 2L)))
                .toCompletableFuture()
                .get(5, TimeUnit.SECONDS);
        assertEquals(StateMutationStatus.APPLIED, bbResult.getStatus());

        StateMutationResult staleRemove = service.removeMember(new ClanStateMutations.RemoveMemberMutation(
                1L, 2L, recruit))
                .toCompletableFuture()
                .get(5, TimeUnit.SECONDS);
        assertEquals(StateMutationStatus.REJECTED, staleRemove.getStatus());
        assertTrue(manager.getClan("TENK").isMember(recruit));

        StateMutationResult appliedRemove = service.removeMember(new ClanStateMutations.RemoveMemberMutation(
                1L, 3L, recruit))
                .toCompletableFuture()
                .get(5, TimeUnit.SECONDS);
        assertEquals(StateMutationStatus.APPLIED, appliedRemove.getStatus());
        assertFalse(manager.getClan("TENK").isMember(recruit));
    }

    @Test
    void removeMemberPropagatesIdenticalRosterAcrossThreeProjections() throws Exception {
        UUID leader = UUID.randomUUID();
        UUID recruit = UUID.randomUUID();
        seedClanWithRecruit(leader, recruit);

        StateMutationResult result = service.removeMember(new ClanStateMutations.RemoveMemberMutation(
                1L, 2L, recruit))
                .toCompletableFuture()
                .get(5, TimeUnit.SECONDS);
        assertEquals(StateMutationStatus.APPLIED, result.getStatus());

        fanOutFromRepository(1L);

        for (ClanManager projectionManager : new ClanManager[]{manager, manager2, manager3}) {
            Clan clan = projectionManager.getClan("TENK");
            assertNotNull(clan);
            assertEquals(1, clan.getMembers().size());
            assertFalse(clan.isMember(recruit));
        }
        assertEquals(3L, projection.versionOf(StateAggregate.clan(1L)));
        assertEquals(3L, projection2.versionOf(StateAggregate.clan(1L)));
        assertEquals(3L, projection3.versionOf(StateAggregate.clan(1L)));
    }

    private void fanOutFromRepository(long clanId) throws Exception {
        Optional<ClanStateSnapshot> snapshot = repository.loadClan(clanId);
        assertTrue(snapshot.isPresent());
        projection2.replace(snapshot.get());
        projection3.replace(snapshot.get());
    }

    private void seedClanWithRecruit(UUID leader, UUID recruit) throws Exception {
        assertEquals(StateMutationStatus.APPLIED, service.createClan(new ClanStateMutations.CreateClanMutation(
                1L, "TENK", "Ten Killers", true, leader, "Leader"))
                .toCompletableFuture()
                .get(5, TimeUnit.SECONDS)
                .getStatus());
        assertEquals(StateMutationStatus.APPLIED, service.addMember(new ClanStateMutations.AddMemberMutation(
                1L, 1L, recruit, "Recruit"))
                .toCompletableFuture()
                .get(5, TimeUnit.SECONDS)
                .getStatus());
    }

    private void createSchema(Connection connection) throws Exception {
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE sc_clans ("
                    + "id INTEGER PRIMARY KEY, verified INTEGER, tag TEXT, color_tag TEXT, name TEXT, "
                    + "description TEXT, friendly_fire INTEGER, founded INTEGER, last_used INTEGER, "
                    + "packed_allies TEXT, packed_rivals TEXT, packed_bb TEXT, cape_url TEXT, flags TEXT, "
                    + "balance REAL, fee_enabled INTEGER, fee_value REAL, ranks TEXT, banner TEXT, "
                    + "state_version INTEGER NOT NULL DEFAULT 0)");
            statement.execute("CREATE TABLE sc_players ("
                    + "uuid TEXT PRIMARY KEY, name TEXT, leader INTEGER, tag TEXT, friendly_fire INTEGER, "
                    + "neutral_kills INTEGER, ally_kills INTEGER, rival_kills INTEGER, civilian_kills INTEGER, "
                    + "deaths INTEGER, last_seen INTEGER, join_date INTEGER, packed_past_clans TEXT, "
                    + "trusted INTEGER, flags TEXT, locale TEXT, resign_times TEXT, "
                    + "state_version INTEGER NOT NULL DEFAULT 0)");
            statement.execute("CREATE TABLE sc_state_outbox ("
                    + "event_id TEXT PRIMARY KEY, group_id TEXT NOT NULL, aggregate_type TEXT NOT NULL, "
                    + "aggregate_id TEXT NOT NULL, state_version INTEGER NOT NULL, event_type TEXT NOT NULL, "
                    + "schema_version INTEGER NOT NULL, payload TEXT NOT NULL, created_at INTEGER NOT NULL, "
                    + "published_at INTEGER NULL, stream_id TEXT NULL, attempts INTEGER NOT NULL DEFAULT 0, "
                    + "last_error TEXT NULL, "
                    + "UNIQUE (group_id, aggregate_type, aggregate_id, state_version, event_type))");
        }
    }
}

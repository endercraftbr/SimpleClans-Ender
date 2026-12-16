package net.sacredlabyrinth.phaed.simpleclans.state;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.TimeUnit;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.REQUIRE_VERIFICATION;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DefaultClanStateServiceTest {

    private static final String GROUP_ID = "survival";

    private Connection connection;
    private JdbcClanStateRepository repository;
    private ClanManager manager;
    private ClanStateProjection projection;
    private DefaultClanStateService service;
    private MockedStatic<SimpleClans> simpleClansStatic;
    private Executor jdbcExecutor;
    private Executor mainExecutor;

    @BeforeEach
    void setUp() throws Exception {
        SimpleClans plugin = mock(SimpleClans.class);
        SettingsManager settings = mock(SettingsManager.class);
        when(plugin.getSettingsManager()).thenReturn(settings);
        when(settings.is(REQUIRE_VERIFICATION)).thenReturn(false);
        simpleClansStatic = Mockito.mockStatic(SimpleClans.class);
        simpleClansStatic.when(SimpleClans::getInstance).thenReturn(plugin);

        Class.forName("org.sqlite.JDBC");
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        createSchema(connection);
        repository = new JdbcClanStateRepository(() -> connection, "sc_", GROUP_ID, false);

        manager = new ClanManager();
        mainExecutor = Runnable::run;
        jdbcExecutor = ForkJoinPool.commonPool();
        projection = new BukkitClanStateProjection(manager);
        ClanStateCoordinator coordinator = new LocalClanStateCoordinator(
                repository, projection, jdbcExecutor, mainExecutor);
        service = new DefaultClanStateService(repository, coordinator, jdbcExecutor);
    }

    @AfterEach
    void tearDown() throws Exception {
        simpleClansStatic.close();
        connection.close();
    }

    @Test
    void createClanCommitsAndProjectsLeader() throws Exception {
        UUID leader = UUID.randomUUID();

        StateMutationResult result = service.createClan(new ClanStateMutations.CreateClanMutation(
                1L, "TENK", "Ten Killers", true, leader, "Leader"))
                .toCompletableFuture()
                .get(5, TimeUnit.SECONDS);

        assertEquals(StateMutationStatus.APPLIED, result.getStatus());
        assertEquals(1L, result.getCommittedVersion());
        Clan clan = manager.getClan("TENK");
        assertNotNull(clan);
        assertEquals(1, clan.getMembers().size());
        ClanPlayer leaderPlayer = manager.getClanPlayer(leader);
        assertNotNull(leaderPlayer);
        assertTrue(leaderPlayer.isLeader());
        assertEquals(clan, leaderPlayer.getClan());
        assertEquals(1L, projection.versionOf(StateAggregate.clan(1L)));
    }

    @Test
    void addMemberUpdatesProjectedRoster() throws Exception {
        UUID leader = UUID.randomUUID();
        UUID recruit = UUID.randomUUID();
        seedClan(leader);

        StateMutationResult result = service.addMember(new ClanStateMutations.AddMemberMutation(
                1L, 1L, recruit, "Recruit"))
                .toCompletableFuture()
                .get(5, TimeUnit.SECONDS);

        assertEquals(StateMutationStatus.APPLIED, result.getStatus());
        Clan clan = manager.getClan("TENK");
        assertEquals(2, clan.getMembers().size());
        assertTrue(clan.isMember(recruit));
        assertEquals(2L, projection.versionOf(StateAggregate.clan(1L)));
    }

    @Test
    void staleVersionIsRejectedWithoutChangingProjection() throws Exception {
        UUID leader = UUID.randomUUID();
        UUID recruit = UUID.randomUUID();
        seedClan(leader);

        StateMutationResult result = service.addMember(new ClanStateMutations.AddMemberMutation(
                1L, 0L, recruit, "Recruit"))
                .toCompletableFuture()
                .get(5, TimeUnit.SECONDS);

        assertEquals(StateMutationStatus.REJECTED, result.getStatus());
        assertEquals(1, manager.getClan("TENK").getMembers().size());
        assertEquals(1L, projection.versionOf(StateAggregate.clan(1L)));
    }

    @Test
    void removeMemberUpdatesMemoryExactlyOnce() throws Exception {
        UUID leader = UUID.randomUUID();
        UUID recruit = UUID.randomUUID();
        seedClan(leader);
        service.addMember(new ClanStateMutations.AddMemberMutation(
                1L, 1L, recruit, "Recruit"))
                .toCompletableFuture()
                .get(5, TimeUnit.SECONDS);

        StateMutationResult result = service.removeMember(new ClanStateMutations.RemoveMemberMutation(
                1L, 2L, recruit))
                .toCompletableFuture()
                .get(5, TimeUnit.SECONDS);

        assertEquals(StateMutationStatus.APPLIED, result.getStatus());
        Clan clan = manager.getClan("TENK");
        assertEquals(1, clan.getMembers().size());
        assertFalse(clan.isMember(recruit));
        ClanPlayer removed = manager.getAnyClanPlayer(recruit);
        assertNotNull(removed);
        assertNull(removed.getClan());
    }

    private void seedClan(UUID leader) throws Exception {
        StateMutationResult created = service.createClan(new ClanStateMutations.CreateClanMutation(
                1L, "TENK", "Ten Killers", true, leader, "Leader"))
                .toCompletableFuture()
                .get(5, TimeUnit.SECONDS);
        assertEquals(StateMutationStatus.APPLIED, created.getStatus());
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

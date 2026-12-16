package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.state.BukkitClanStateProjection;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateMutations;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateRepository;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateService;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.DefaultClanStateService;
import net.sacredlabyrinth.phaed.simpleclans.state.JdbcClanStateRepository;
import net.sacredlabyrinth.phaed.simpleclans.state.LocalClanStateCoordinator;
import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateMutationResult;
import net.sacredlabyrinth.phaed.simpleclans.state.StateMutationStatus;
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
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.REQUIRE_VERIFICATION;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Verifies that authoritative SQL snapshots converge to identical projections on three independent
 * in-memory clan managers. Distributed transport fan-out is covered by {@link StateSyncBarrierTest}
 * and {@link ClanStateRuntimeTest}; this test focuses on snapshot equality after membership flows.
 */
class ThreeInstanceStateConsistencyTest {

    private static final String GROUP = "survival";

    private Connection connection;
    private ClanStateRepository repository;
    private MockedStatic<SimpleClans> simpleClansStatic;
    private ClanStateService service;
    private ClanManager manager1;
    private ClanManager manager2;
    private ClanManager manager3;
    private BukkitClanStateProjection projection1;
    private BukkitClanStateProjection projection2;
    private BukkitClanStateProjection projection3;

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
        repository = new JdbcClanStateRepository(() -> connection, "sc_", GROUP, false);

        manager1 = new ClanManager();
        manager2 = new ClanManager();
        manager3 = new ClanManager();
        projection1 = new BukkitClanStateProjection(manager1);
        projection2 = new BukkitClanStateProjection(manager2);
        projection3 = new BukkitClanStateProjection(manager3);
        service = new DefaultClanStateService(
                repository,
                new LocalClanStateCoordinator(repository, projection1, Runnable::run, Runnable::run),
                Executors.newSingleThreadExecutor());
    }

    @AfterEach
    void tearDown() throws Exception {
        simpleClansStatic.close();
        connection.close();
    }

    @Test
    void membershipMutationsProduceIdenticalSnapshotsOnThreeProjections() throws Exception {
        UUID leader = UUID.randomUUID();
        UUID recruit = UUID.randomUUID();

        assertApplied(service.createClan(new ClanStateMutations.CreateClanMutation(
                1L, "TENK", "Ten Killers", true, leader, "Leader")));
        fanOutFromRepository(1L);

        assertApplied(service.addMember(new ClanStateMutations.AddMemberMutation(
                1L, 1L, recruit, "Recruit")));
        fanOutFromRepository(1L);

        assertApplied(service.promote(new ClanStateMutations.PromoteMemberMutation(
                1L, 2L, recruit)));
        fanOutFromRepository(1L);

        for (ClanManager manager : new ClanManager[]{manager1, manager2, manager3}) {
            Clan clan = manager.getClan("TENK");
            assertNotNull(clan);
            assertEquals(2, clan.getMembers().size());
            assertTrue(clan.isMember(recruit));
            ClanPlayer recruitPlayer = manager.getClanPlayer(recruit);
            assertNotNull(recruitPlayer);
            assertTrue(recruitPlayer.isLeader());
        }
        assertVersionsEqual(3L);
    }

    private void fanOutFromRepository(long clanId) throws Exception {
        Optional<ClanStateSnapshot> snapshot = repository.loadClan(clanId);
        assertTrue(snapshot.isPresent());
        projection2.replace(snapshot.get());
        projection3.replace(snapshot.get());
    }

    private void assertVersionsEqual(long expectedVersion) {
        StateAggregate aggregate = StateAggregate.clan(1L);
        assertEquals(expectedVersion, projection1.versionOf(aggregate));
        assertEquals(expectedVersion, projection2.versionOf(aggregate));
        assertEquals(expectedVersion, projection3.versionOf(aggregate));
    }

    private static void assertApplied(java.util.concurrent.CompletionStage<StateMutationResult> stage) throws Exception {
        StateMutationResult result = stage.toCompletableFuture().get(10, TimeUnit.SECONDS);
        assertEquals(StateMutationStatus.APPLIED, result.getStatus());
    }

    private static void createSchema(Connection connection) throws Exception {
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

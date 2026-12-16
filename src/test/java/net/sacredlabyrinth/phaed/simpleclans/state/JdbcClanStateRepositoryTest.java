package net.sacredlabyrinth.phaed.simpleclans.state;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JdbcClanStateRepositoryTest {

    private static final String GROUP_ID = "survival";
    private Connection connection;
    private JdbcClanStateRepository repository;

    @BeforeEach
    void setUp() throws Exception {
        Class.forName("org.sqlite.JDBC");
        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        createSchema(connection);
        repository = new JdbcClanStateRepository(() -> connection, "sc_", GROUP_ID, false);
    }

    @Test
    void clanInsertIncrementsVersionAndWritesOutbox() throws Exception {
        ClanStateSnapshot snapshot = baseClanSnapshot(1L, "TENK");

        StateCommit commit = repository.mutateClan(ClanStateCommand.insert(snapshot));

        assertTrue(commit.isApplied());
        assertEquals(1L, commit.getNewVersion());
        Optional<ClanStateSnapshot> loaded = repository.loadClan(1L);
        assertTrue(loaded.isPresent());
        assertEquals(1L, loaded.get().getStateVersion());
        assertEquals(1, repository.findUnpublished(10).size());
    }

    @Test
    void staleClanUpdateIsRejectedWithoutOverwritingVersion() throws Exception {
        ClanStateSnapshot initial = baseClanSnapshot(1L, "TENK");
        repository.mutateClan(ClanStateCommand.insert(initial));

        ClanStateSnapshot stale = new ClanStateSnapshot(
                1L, false, "TENK", "TENK", "Stale", "", false, 1L, 1L,
                "", "", "", "", false, 0.0, "", null, 1L, Collections.emptyList());
        StateCommit rejected = repository.mutateClan(ClanStateCommand.update(stale, 0L));

        assertFalse(rejected.isApplied());
        assertEquals(StateMutationStatus.REJECTED, rejected.getStatus());
        assertEquals(1L, rejected.getNewVersion());
        assertEquals("TENK", repository.loadClan(1L).get().getName());
    }

    @Test
    void mutateClansRollsBackWhenSecondCommandConflicts() throws Exception {
        ClanStateSnapshot first = baseClanSnapshot(1L, "ONE");
        ClanStateSnapshot second = baseClanSnapshot(2L, "TWO");
        repository.mutateClan(ClanStateCommand.insert(first));
        repository.mutateClan(ClanStateCommand.insert(second));

        ClanStateSnapshot firstUpdate = new ClanStateSnapshot(
                1L, false, "ONE", "ONE", "OneUpdated", "", false, 1L, 1L,
                "", "", "", "", false, 0.0, "", null, 1L, Collections.emptyList());
        ClanStateSnapshot staleSecond = new ClanStateSnapshot(
                2L, false, "TWO", "TWO", "TwoUpdated", "", false, 1L, 1L,
                "", "", "", "", false, 0.0, "", null, 1L, Collections.emptyList());
        List<StateCommit> commits = repository.mutateClans(Arrays.asList(
                ClanStateCommand.update(firstUpdate, 1L),
                ClanStateCommand.update(staleSecond, 0L)));

        assertEquals(1, commits.size());
        assertFalse(commits.get(0).isApplied());
        assertEquals("ONE", repository.loadClan(1L).get().getName());
        assertEquals("TWO", repository.loadClan(2L).get().getName());
    }

    @Test
    void playerUpdateIncrementsVersionAndPersistsProfileFields() throws Exception {
        UUID uuid = UUID.randomUUID();
        PlayerStateSnapshot initial = new PlayerStateSnapshot(
                uuid, "Alice", false, 1, 0, 0, 0, 0, 1L,
                "", "", "", "en", false, false, 0L);
        repository.mutatePlayer(PlayerStateCommand.insert(initial));

        PlayerStateSnapshot updated = new PlayerStateSnapshot(
                uuid, "Alice", false, 3, 0, 0, 0, 0, 1L,
                "", "", "", "en", false, false, 1L);
        StateCommit commit = repository.mutatePlayer(PlayerStateCommand.update(updated, 1L));

        assertTrue(commit.isApplied());
        assertEquals(2L, commit.getNewVersion());
        PlayerStateSnapshot loaded = repository.loadPlayer(uuid).get();
        assertEquals(3, loaded.getNeutralKills());
    }

    @Test
    void loadClanIncludesRosterFromPlayersTable() throws Exception {
        UUID uuid = UUID.randomUUID();
        ClanMemberSnapshot member = new ClanMemberSnapshot(uuid, "Alice", true, true, "mod", 10L, "TENK");
        ClanStateSnapshot snapshot = new ClanStateSnapshot(
                1L, false, "TENK", "TENK", "TENK", "", false, 1L, 1L,
                "", "", "", "", false, 0.0, "", null, 0L, Collections.singletonList(member));
        repository.mutateClan(ClanStateCommand.insert(snapshot));

        ClanStateSnapshot loaded = repository.loadClan(1L).get();
        assertEquals(1, loaded.getRoster().size());
        assertEquals(uuid, loaded.getRoster().get(0).getPlayerUuid());
        assertEquals("mod", loaded.getRoster().get(0).getRankId());
    }

    @Test
    void markPublishedClearsUnpublishedQueue() throws Exception {
        repository.mutateClan(ClanStateCommand.insert(baseClanSnapshot(1L, "TENK")));
        OutboxRecord record = repository.findUnpublished(1).get(0);

        repository.markPublished(record.getEventId(), "1-0");

        assertTrue(repository.findUnpublished(10).isEmpty());
    }

    private ClanStateSnapshot baseClanSnapshot(long clanId, String tag) {
        return new ClanStateSnapshot(
                clanId, false, tag, tag, tag, "", false, 1L, 1L,
                "", "", "", "", false, 0.0, "", null, 0L, Collections.emptyList());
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

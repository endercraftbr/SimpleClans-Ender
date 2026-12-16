package net.sacredlabyrinth.phaed.simpleclans.state;

import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClanStateSchemaTest {

    @Test
    void migrateCreatesVersionColumnsAndOutbox() throws Exception {
        try (Connection connection = newConnection()) {
            createLegacyPlayersTable(connection);

            ClanStateSchema.migrate(connection, "sc_", false);

            assertTrue(ClanStateSchema.columnExists(connection, "sc_clans", "state_version"));
            assertTrue(ClanStateSchema.columnExists(connection, "sc_players", "state_version"));
            assertTrue(ClanStateSchema.tableExists(connection, "sc_state_outbox"));
        }
    }

    @Test
    void migrateCopiesMembershipVersionToStateVersion() throws Exception {
        try (Connection connection = newConnection()) {
            createLegacyPlayersTable(connection);
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("INSERT INTO sc_players (uuid, name, membership_version) "
                        + "VALUES ('11111111-1111-1111-1111-111111111111', 'Alice', 4)");
            }

            ClanStateSchema.migrate(connection, "sc_", false);

            try (Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery(
                         "SELECT state_version FROM sc_players WHERE uuid = '11111111-1111-1111-1111-111111111111'")) {
                assertTrue(result.next());
                assertEquals(4L, result.getLong("state_version"));
            }
            assertTrue(!ClanStateSchema.columnExists(connection, "sc_players", "membership_version"));
        }
    }

    @Test
    void migrateIsIdempotent() throws Exception {
        try (Connection connection = newConnection()) {
            createLegacyPlayersTable(connection);
            ClanStateSchema.migrate(connection, "sc_", false);
            ClanStateSchema.migrate(connection, "sc_", false);

            try (Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery(
                         "SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'sc_state_outbox'")) {
                assertTrue(result.next());
            }
        }
    }

    private Connection newConnection() throws Exception {
        Class.forName("org.sqlite.JDBC");
        return DriverManager.getConnection("jdbc:sqlite::memory:");
    }

    private void createLegacyPlayersTable(Connection connection) throws Exception {
        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE sc_clans ("
                    + "id INTEGER PRIMARY KEY, verified INTEGER, tag TEXT, color_tag TEXT, name TEXT, "
                    + "description TEXT, friendly_fire INTEGER, founded INTEGER, last_used INTEGER, "
                    + "packed_allies TEXT, packed_rivals TEXT, packed_bb TEXT, cape_url TEXT, flags TEXT, "
                    + "balance REAL, fee_enabled INTEGER, fee_value REAL, ranks TEXT, banner TEXT)");
            statement.execute("CREATE TABLE sc_players ("
                    + "uuid TEXT PRIMARY KEY, name TEXT, leader INTEGER, tag TEXT, friendly_fire INTEGER, "
                    + "neutral_kills INTEGER, ally_kills INTEGER, rival_kills INTEGER, civilian_kills INTEGER, "
                    + "deaths INTEGER, last_seen INTEGER, join_date INTEGER, packed_past_clans TEXT, "
                    + "trusted INTEGER, flags TEXT, locale TEXT, resign_times TEXT, "
                    + "membership_version INTEGER NOT NULL DEFAULT 0)");
        }
    }
}

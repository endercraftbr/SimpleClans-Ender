package net.sacredlabyrinth.phaed.simpleclans.state;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

public final class ClanStateSchema {

    private ClanStateSchema() {
    }

    public static void migrate(Connection connection, String tablePrefix, boolean mysql) throws SQLException {
        String clansTable = tablePrefix + "clans";
        String playersTable = tablePrefix + "players";
        String outboxTable = tablePrefix + "state_outbox";

        ensureStateVersionColumn(connection, clansTable, mysql);
        boolean addedPlayersStateVersion = ensureStateVersionColumn(connection, playersTable, mysql);
        if (addedPlayersStateVersion && columnExists(connection, playersTable, "membership_version")) {
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate(
                        "UPDATE `" + playersTable + "` SET state_version = membership_version "
                                + "WHERE membership_version > 0 AND state_version = 0");
            }
        }

        if (!tableExists(connection, outboxTable)) {
            try (Statement statement = connection.createStatement()) {
                statement.execute(buildOutboxDdl(outboxTable, mysql));
            }
        }

        if (columnExists(connection, playersTable, "membership_version")) {
            try (Statement statement = connection.createStatement()) {
                statement.execute("ALTER TABLE `" + playersTable + "` DROP COLUMN `membership_version`");
            }
        }
    }

    private static boolean ensureStateVersionColumn(Connection connection, String table, boolean mysql) throws SQLException {
        if (columnExists(connection, table, "state_version")) {
            return false;
        }
        String type = mysql ? "BIGINT" : "INTEGER";
        try (Statement statement = connection.createStatement()) {
            statement.execute("ALTER TABLE `" + table + "` ADD COLUMN state_version " + type + " NOT NULL DEFAULT 0");
        }
        return true;
    }

    private static String buildOutboxDdl(String outboxTable, boolean mysql) {
        String payloadType = mysql ? "LONGTEXT" : "TEXT";
        String lastErrorType = mysql ? "TEXT" : "TEXT";
        return "CREATE TABLE `" + outboxTable + "` ("
                + "event_id VARCHAR(36) PRIMARY KEY,"
                + "group_id VARCHAR(64) NOT NULL,"
                + "aggregate_type VARCHAR(16) NOT NULL,"
                + "aggregate_id VARCHAR(64) NOT NULL,"
                + "state_version BIGINT NOT NULL,"
                + "event_type VARCHAR(16) NOT NULL,"
                + "schema_version INT NOT NULL,"
                + "payload " + payloadType + " NOT NULL,"
                + "created_at BIGINT NOT NULL,"
                + "published_at BIGINT NULL,"
                + "stream_id VARCHAR(64) NULL,"
                + "attempts INT NOT NULL DEFAULT 0,"
                + "last_error " + lastErrorType + " NULL,"
                + "UNIQUE (group_id, aggregate_type, aggregate_id, state_version, event_type)"
                + ")";
    }

    static boolean tableExists(Connection connection, String tableName) throws SQLException {
        DatabaseMetaData metadata = connection.getMetaData();
        try (ResultSet result = metadata.getTables(null, null, tableName, new String[]{"TABLE"})) {
            if (result.next()) {
                return true;
            }
        }
        try (ResultSet result = metadata.getTables(null, null, tableName.toLowerCase(), new String[]{"TABLE"})) {
            return result.next();
        }
    }

    static boolean columnExists(Connection connection, String tableName, String columnName) throws SQLException {
        DatabaseMetaData metadata = connection.getMetaData();
        try (ResultSet result = metadata.getColumns(null, null, tableName, columnName)) {
            if (result.next()) {
                return true;
            }
        }
        try (ResultSet result = metadata.getColumns(null, null, tableName.toLowerCase(), columnName.toLowerCase())) {
            return result.next();
        }
    }
}

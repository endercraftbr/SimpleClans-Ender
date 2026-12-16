package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.managers.SyncSettingsManager;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.regex.Pattern;

final class LeagueDatabase implements AutoCloseable, LeagueStorage.Backend {

    private static final Pattern PREFIX_PATTERN = Pattern.compile("[A-Za-z0-9_]+");

    private final String jdbcUrl;
    private final String username;
    private final String password;
    private final String tablePrefix;

    LeagueDatabase(SyncSettingsManager settings) {
        this.jdbcUrl = buildJdbcUrl(settings);
        this.username = settings.getLeagueMysqlUsername();
        this.password = settings.getLeagueMysqlPassword();
        this.tablePrefix = validatePrefix(settings.getLeagueTablePrefix());
    }

    @Override
    public Connection openConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, username, password);
    }

    @Override
    public String getTableName(String logicalName) {
        return tablePrefix + logicalName;
    }

    @Override
    public boolean isUsingMysql() {
        return true;
    }

    @Override
    public boolean closesConnections() {
        return true;
    }

    void createSchema() {
        new LeagueStorage(this).createTables();
    }

    boolean validateSchema() {
        try (Connection connection = openConnection()) {
            return tableExists(connection, getTableName("league_periods"))
                    && tableExists(connection, getTableName("league_point_entries"));
        } catch (SQLException ex) {
            return false;
        }
    }

    @Override
    public void close() {
    }

    private boolean tableExists(Connection connection, String tableName) throws SQLException {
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

    private static String buildJdbcUrl(SyncSettingsManager settings) {
        return "jdbc:mysql://" + settings.getLeagueMysqlHost() + ":" + settings.getLeagueMysqlPort()
                + "/" + settings.getLeagueMysqlDatabase()
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    }

    private static String validatePrefix(String prefix) {
        if (prefix == null || !PREFIX_PATTERN.matcher(prefix).matches()) {
            throw new IllegalArgumentException("Invalid league table prefix");
        }
        return prefix;
    }
}

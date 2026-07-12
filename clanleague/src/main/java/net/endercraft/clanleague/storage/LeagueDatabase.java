package net.endercraft.clanleague.storage;

import net.endercraft.clanleague.config.LeagueSettings;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.regex.Pattern;

public final class LeagueDatabase implements AutoCloseable, LeagueStorage.Backend {

    private static final Pattern PREFIX_PATTERN = Pattern.compile("[A-Za-z0-9_]+");

    private final String jdbcUrl;
    private final String username;
    private final String password;
    private final String tablePrefix;

    public LeagueDatabase(LeagueSettings settings) {
        this.jdbcUrl = buildJdbcUrl(settings);
        this.username = settings.getMysqlUsername();
        this.password = settings.getMysqlPassword();
        this.tablePrefix = validatePrefix(settings.getTablePrefix());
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

    public boolean validateSchema() {
        try (Connection connection = openConnection()) {
            return tableExists(connection, getTableName("league_periods"))
                    && tableExists(connection, getTableName("league_point_entries"));
        } catch (SQLException ex) {
            return false;
        }
    }

    private static String buildJdbcUrl(LeagueSettings settings) {
        return "jdbc:mysql://" + settings.getMysqlHost() + ":" + settings.getMysqlPort()
                + "/" + settings.getMysqlDatabase()
                + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    }

    private static String validatePrefix(String prefix) {
        if (prefix == null || !PREFIX_PATTERN.matcher(prefix).matches()) {
            throw new IllegalArgumentException("Invalid league table prefix");
        }
        return prefix;
    }
}

package net.endercraft.clanleague;

import net.endercraft.clanleague.config.LeagueSettings;
import net.endercraft.clanleague.internal.LeagueBootstrap;
import net.endercraft.clanleague.storage.LeagueStorage;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ClanLeaguePluginLifecycleTest {

    @Test
    public void coreCreatesSchemaAndStartsAvailable() throws Exception {
        SqliteMemoryBackend backend = new SqliteMemoryBackend();
        LeagueBootstrap bootstrap = new LeagueBootstrap(Logger.getLogger("test"), settings(LeagueRole.CORE, ""), backend);

        assertTrue(bootstrap.start());
        assertTrue(bootstrap.isAvailable());
        assertNotNull(bootstrap.getManager());
        assertNotNull(bootstrap.getPointsService());
        assertNotNull(bootstrap.getQueryService());
        bootstrap.shutdown();
    }

    @Test
    public void nodeDisabledWhenSchemaMissing() throws Exception {
        SqliteMemoryBackend backend = new SqliteMemoryBackend();
        LeagueBootstrap bootstrap = new LeagueBootstrap(Logger.getLogger("test"), settings(LeagueRole.NODE, "survival"), backend);

        assertFalse(bootstrap.start());
        assertFalse(bootstrap.isAvailable());
        assertNull(bootstrap.getPointsService());
    }

    @Test
    public void nodeStartsWhenSchemaExists() throws Exception {
        SqliteMemoryBackend backend = new SqliteMemoryBackend();
        new LeagueStorage(backend).createTables();
        LeagueBootstrap bootstrap = new LeagueBootstrap(Logger.getLogger("test"), settings(LeagueRole.NODE, "survival"), backend);

        assertTrue(bootstrap.start());
        assertTrue(bootstrap.isAvailable());
        assertNotNull(bootstrap.getPointsService());
        bootstrap.shutdown();
    }

    private LeagueSettings settings(LeagueRole role, String groupId) throws Exception {
        String yaml = "role: " + role.name().toLowerCase() + "\n"
                + "server-id: test-1\n"
                + "group-id: " + groupId + "\n"
                + "time-zone: America/Sao_Paulo\n"
                + "monthly-display-name-format: 'Mensal {year}-{month}'\n"
                + "mysql:\n"
                + "  host: localhost\n"
                + "  port: 3306\n"
                + "  database: clanleague\n"
                + "  username: clanleague\n"
                + "  password: ''\n"
                + "  table-prefix: 'cl_'\n"
                + "redis:\n"
                + "  enabled: false\n"
                + "groups:\n"
                + "  survival:\n"
                + "    display-name: Survival\n";
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new StringReader(yaml));
        return LeagueSettings.load(config);
    }

    private static final class SqliteMemoryBackend implements LeagueStorage.Backend {
        private final Connection connection;

        private SqliteMemoryBackend() throws SQLException {
            connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        }

        @Override
        public Connection openConnection() {
            return connection;
        }

        @Override
        public String getTableName(String name) {
            return "cl_" + name;
        }

        @Override
        public boolean isUsingMysql() {
            return false;
        }

        @Override
        public boolean closesConnections() {
            return false;
        }
    }
}

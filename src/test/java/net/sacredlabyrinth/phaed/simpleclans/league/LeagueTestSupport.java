package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.LeagueSettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SyncSettingsManager;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.logging.Logger;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

final class LeagueTestSupport {

    private LeagueTestSupport() {
    }

    static StartedModule startModule(Path tempDir, LeagueRole role, String serverId, String groupId,
                                     LeagueStorage.Backend backend) {
        SimpleClans plugin = mock(SimpleClans.class);
        LeagueSettingsManager leagueSettings = mock(LeagueSettingsManager.class);
        SyncSettingsManager syncSettings = mock(SyncSettingsManager.class);
        when(syncSettings.getLeagueRole()).thenReturn(role);
        when(syncSettings.getServerId()).thenReturn(serverId);
        when(syncSettings.getGroupId()).thenReturn(groupId == null ? "" : groupId);
        when(syncSettings.getLeagueMysqlHost()).thenReturn("localhost");
        when(syncSettings.getLeagueMysqlPort()).thenReturn(3306);
        when(syncSettings.getLeagueMysqlDatabase()).thenReturn("league");
        when(syncSettings.getLeagueMysqlUsername()).thenReturn("league");
        when(syncSettings.getLeagueMysqlPassword()).thenReturn("");
        when(syncSettings.getLeagueTablePrefix()).thenReturn("sc_");
        when(plugin.getLogger()).thenReturn(Logger.getLogger("LeagueTestSupport"));
        when(plugin.getLeagueSettingsManager()).thenReturn(leagueSettings);
        when(plugin.getSyncSettingsManager()).thenReturn(syncSettings);
        when(plugin.getProxyManager()).thenReturn(null);
        when(leagueSettings.isEnabled()).thenReturn(true);
        when(leagueSettings.getTimeZone()).thenReturn("America/Sao_Paulo");
        when(leagueSettings.getMonthlyDisplayNameFormat()).thenReturn("Liga Mensal %month%/%year%");
        java.util.Map<String, String> groups = new java.util.LinkedHashMap<>();
        groups.put("survival", "Survival");
        groups.put("oneblock", "OneBlock");
        when(leagueSettings.getGroups()).thenReturn(groups);

        LeagueModule module = new LeagueModule(plugin, backend);
        return new StartedModule(plugin, module);
    }

    static void seedMonthlyPeriod(LeagueStorage storage) {
        storage.insertPeriod(new LeaguePeriod(0L, LeaguePeriodType.MONTHLY, "monthly-2026-07",
                "July", LocalDateTime.of(2026, 7, 1, 0, 0), LocalDateTime.of(2026, 8, 1, 0, 0),
                LeaguePeriodStatus.ACTIVE, null, null, LocalDateTime.of(2026, 7, 1, 0, 0), "system"));
    }

    static final class StartedModule {
        final SimpleClans plugin;
        final LeagueModule module;

        StartedModule(SimpleClans plugin, LeagueModule module) {
            this.plugin = plugin;
            this.module = module;
        }
    }

    static final class SqliteMemoryBackend implements LeagueStorage.Backend {
        private final Connection connection;

        SqliteMemoryBackend() throws SQLException {
            connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        }

        @Override
        public Connection openConnection() {
            return connection;
        }

        @Override
        public String getTableName(String name) {
            return "sc_" + name;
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

    static final class FailingBackend implements LeagueStorage.Backend {
        @Override
        public Connection openConnection() throws SQLException {
            throw new SQLException("connection refused");
        }

        @Override
        public String getTableName(String name) {
            return "sc_" + name;
        }

        @Override
        public boolean isUsingMysql() {
            return false;
        }

        @Override
        public boolean closesConnections() {
            return true;
        }
    }
}

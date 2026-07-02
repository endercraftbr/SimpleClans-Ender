package net.sacredlabyrinth.phaed.simpleclans.league;

import org.junit.jupiter.api.Test;

import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LeagueStorageSqlTest {

    @Test
    public void ddlUsesPrefixedTables() {
        LeagueStorage storage = storage(true);
        String sql = join(storage.createTableStatements(true));

        assertTrue(sql.contains("sc_league_periods"));
        assertTrue(sql.contains("sc_league_point_entries"));
        assertTrue(sql.contains("sc_league_reward_runs"));
    }

    @Test
    public void mysqlDdlUsesAutoIncrement() {
        String sql = join(storage(true).createTableStatements(true));

        assertTrue(sql.contains("auto_increment"));
    }

    @Test
    public void sqliteDdlUsesAutoincrement() {
        String sql = join(storage(false).createTableStatements(false));

        assertTrue(sql.contains("AUTOINCREMENT"));
    }

    @Test
    public void rewardRunsSuccessKeyIsUnique() {
        String sql = join(storage(true).createTableStatements(true));

        assertTrue(sql.contains("UNIQUE KEY `uq_sc_league_reward_success` (`success_key`)"));
    }

    @Test
    public void ddlDoesNotInlineUserValues() {
        String sql = join(storage(true).createTableStatements(true));

        assertFalse(sql.contains("created_by = '"));
        assertFalse(sql.contains("clan_tag = '"));
        assertFalse(sql.contains("success_key = '"));
    }

    private LeagueStorage storage(boolean mysql) {
        return new LeagueStorage(new TestBackend(mysql, "sc_"));
    }

    private String join(String[] statements) {
        StringBuilder builder = new StringBuilder();
        for (String statement : statements) {
            builder.append(statement).append('\n');
        }
        return builder.toString();
    }

    private static final class TestBackend implements LeagueStorage.Backend {
        private final boolean mysql;
        private final String prefix;

        private TestBackend(boolean mysql, String prefix) {
            this.mysql = mysql;
            this.prefix = prefix;
        }

        @Override
        public Connection getConnection() {
            return null;
        }

        @Override
        public String getTableName(String name) {
            return prefix + name;
        }

        @Override
        public boolean isUsingMysql() {
            return mysql;
        }
    }
}

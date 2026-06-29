package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.managers.StorageManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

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
        StorageManager manager = mock(StorageManager.class);
        when(manager.getTableName("league_periods")).thenReturn("sc_league_periods");
        when(manager.getTableName("league_point_entries")).thenReturn("sc_league_point_entries");
        when(manager.getTableName("league_reward_runs")).thenReturn("sc_league_reward_runs");
        when(manager.isUsingMysql()).thenReturn(mysql);
        return new LeagueStorage(manager);
    }

    private String join(String[] statements) {
        StringBuilder builder = new StringBuilder();
        for (String statement : statements) {
            builder.append(statement).append('\n');
        }
        return builder.toString();
    }
}

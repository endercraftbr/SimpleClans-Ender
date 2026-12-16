package net.sacredlabyrinth.phaed.simpleclans.league;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LeagueStorageSchemaTest {

    @Test
    public void mysqlPointEntriesUseCompositeIdentity() {
        String sql = join(new LeagueStorage(testBackend(true)).createTableStatements(true));

        assertTrue(sql.contains("clan_group_id"));
        assertTrue(sql.contains("clan_id"));
        assertTrue(sql.contains("clan_group_name_snapshot"));
        assertTrue(sql.contains("operation_key"));
        assertTrue(sql.contains("UNIQUE KEY `uq_sc_league_period_operation` (`period_id`,`operation_key`)"));
        assertFalse(sql.contains("league_reward_runs"));
        assertFalse(sql.contains("rewards_executed"));
    }

    @Test
    public void sqlitePointEntriesUseCompositeIdentity() {
        String sql = join(new LeagueStorage(testBackend(false)).createTableStatements(false));

        assertTrue(sql.contains("clan_group_id"));
        assertTrue(sql.contains("clan_id"));
        assertTrue(sql.contains("operation_key"));
        assertFalse(sql.contains("league_reward_runs"));
        assertFalse(sql.contains("rewards_executed"));
    }

    private LeagueStorage.TestBackend testBackend(boolean mysql) {
        return new LeagueStorage.TestBackend(mysql, "sc_");
    }

    private String join(String[] statements) {
        StringBuilder builder = new StringBuilder();
        for (String statement : statements) {
            builder.append(statement).append('\n');
        }
        return builder.toString();
    }
}

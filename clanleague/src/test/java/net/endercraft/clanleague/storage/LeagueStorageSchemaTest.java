package net.endercraft.clanleague.storage;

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
        assertTrue(sql.contains("uk_period_op"));
        assertTrue(sql.contains("period_id"));
        assertTrue(sql.contains("operation_key"));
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
        return new LeagueStorage.TestBackend(mysql, "cl_");
    }

    private String join(String[] statements) {
        StringBuilder builder = new StringBuilder();
        for (String statement : statements) {
            builder.append(statement).append('\n');
        }
        return builder.toString();
    }
}

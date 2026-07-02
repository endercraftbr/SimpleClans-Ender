package net.sacredlabyrinth.phaed.simpleclans.economy;

import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.OptionalDouble;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class EconomyStorageSqlTest {

    @Test
    public void ddlUsesPrefixedTables() {
        EconomyStorage storage = storage(true);
        String sql = join(storage.createTableStatements(true));

        assertTrue(sql.contains("sc_clan_banks"));
        assertTrue(sql.contains("sc_economy_claims"));
        assertTrue(sql.contains("uq_sc_economy_claim"));
    }

    @Test
    public void sqliteDdlUsesCompositePrimaryKey() {
        String sql = join(storage(false).createTableStatements(false));

        assertTrue(sql.contains("PRIMARY KEY (`tag`, `economy_group`)"));
    }

    @Test
    public void separateBalancesPerEconomyGroup() throws Exception {
        EconomyStorage storage = functionalStorage();

        storage.setBalance("TEST", "survival", 100);
        storage.setBalance("TEST", "oneblock", 50);

        assertEquals(100, storage.getBalance("TEST", "survival").orElse(0));
        assertEquals(50, storage.getBalance("TEST", "oneblock").orElse(0));
    }

    @Test
    public void depositInOneGroupDoesNotChangeAnother() throws Exception {
        EconomyStorage storage = functionalStorage();
        storage.setBalance("TEST", "oneblock", 25);

        storage.deposit("TEST", "survival", 75);

        assertEquals(75, storage.getBalance("TEST", "survival").orElse(0));
        assertEquals(25, storage.getBalance("TEST", "oneblock").orElse(0));
    }

    @Test
    public void concurrentWithdrawDoesNotAllowNegativeBalance() throws Exception {
        EconomyStorage storage = functionalStorage();
        storage.setBalance("TEST", "survival", 100);

        OptionalDouble first = storage.withdraw("TEST", "survival", 80);
        OptionalDouble second = storage.withdraw("TEST", "survival", 80);

        assertTrue(first.isPresent());
        assertEquals(20, first.getAsDouble(), 0.001);
        assertFalse(second.isPresent());
        assertEquals(20, storage.getBalance("TEST", "survival").orElse(0), 0.001);
    }

    @Test
    public void firstClaimIsProcessedSecondIsRejected() throws Exception {
        EconomyStorage storage = functionalStorage();
        LocalDate date = LocalDate.of(2026, 7, 2);

        assertEquals(EconomyClaimResult.CLAIMED,
                storage.tryClaim("survival", EconomyTaskType.MEMBER_FEE, date, "CLAN:uuid"));
        assertEquals(EconomyClaimResult.ALREADY_CLAIMED,
                storage.tryClaim("survival", EconomyTaskType.MEMBER_FEE, date, "CLAN:uuid"));
    }

    @Test
    public void migrationInheritsLegacyBalancesWhenTableEmpty() throws Exception {
        EconomyStorage storage = functionalStorage();

        storage.migrateLegacyBalancesIfEmpty("survival");

        assertEquals(500, storage.getBalance("TEST", "survival").orElse(0), 0.001);
    }

    @Test
    public void migrationDoesNotRunWhenTableAlreadyPopulated() throws Exception {
        EconomyStorage storage = functionalStorage();
        storage.setBalance("OTHER", "survival", 10);

        storage.migrateLegacyBalancesIfEmpty("oneblock");

        assertFalse(storage.getBalance("TEST", "oneblock").isPresent());
    }

    private EconomyStorage storage(boolean mysql) {
        return new EconomyStorage(new TestBackend(null, mysql, "sc_"));
    }

    private EconomyStorage functionalStorage() throws Exception {
        Class.forName("org.sqlite.JDBC");
        Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:");

        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE sc_clans (`tag` TEXT NOT NULL, `balance` REAL NOT NULL)");
            statement.execute("INSERT INTO sc_clans (`tag`, `balance`) VALUES ('TEST', 500)");
        }

        EconomyStorage storage = new EconomyStorage(new TestBackend(connection, false, "sc_"));
        storage.createTables();
        return storage;
    }

    private String join(String[] statements) {
        StringBuilder builder = new StringBuilder();
        for (String statement : statements) {
            builder.append(statement).append('\n');
        }
        return builder.toString();
    }

    private static final class TestBackend implements EconomyStorage.Backend {
        private final Connection connection;
        private final boolean mysql;
        private final String prefix;

        private TestBackend(Connection connection, boolean mysql, String prefix) {
            this.connection = connection;
            this.mysql = mysql;
            this.prefix = prefix;
        }

        @Override
        public Connection getConnection() {
            return connection;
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

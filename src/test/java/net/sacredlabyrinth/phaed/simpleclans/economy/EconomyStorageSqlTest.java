package net.sacredlabyrinth.phaed.simpleclans.economy;

import net.sacredlabyrinth.phaed.simpleclans.EconomyResponse;
import net.sacredlabyrinth.phaed.simpleclans.events.ClanBalanceUpdateEvent;
import net.sacredlabyrinth.phaed.simpleclans.loggers.BankLogger;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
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
        assertTrue(sql.contains("sc_bank_transactions"));
        assertTrue(sql.contains("uq_sc_economy_claim"));
        assertTrue(sql.contains("idx_sc_bank_tx_clan"));
    }

    @Test
    public void sqliteDdlUsesCompositePrimaryKey() {
        String sql = join(storage(false).createTableStatements(false));

        assertTrue(sql.contains("PRIMARY KEY (`tag`, `economy_group`)"));
    }

    @Test
    public void ddlIncludesBankSettingsColumns() {
        EconomyStorage storage = storage(true);
        String sql = join(storage.createTableStatements(true));

        assertTrue(sql.contains("allow_withdraw"));
        assertTrue(sql.contains("allow_deposit"));
        assertTrue(sql.contains("fee_enabled"));
        assertTrue(sql.contains("fee_value"));
        assertTrue(sql.contains("settings_migrated"));
    }

    @Test
    public void bankSettingsAreIsolatedPerEconomyGroup() throws Exception {
        EconomyStorage storage = functionalStorage();
        storage.updateBankSettings("TEST", "survival", true, false, true, 25.0);
        storage.updateBankSettings("TEST", "oneblock", false, true, false, 10.0);

        ClanBankState survival = storage.getBankState("TEST", "survival").orElse(ClanBankState.defaults());
        ClanBankState oneblock = storage.getBankState("TEST", "oneblock").orElse(ClanBankState.defaults());

        assertTrue(survival.isAllowWithdraw());
        assertFalse(survival.isAllowDeposit());
        assertTrue(survival.isFeeEnabled());
        assertEquals(25.0, survival.getFeeValue(), 0.001);

        assertFalse(oneblock.isAllowWithdraw());
        assertTrue(oneblock.isAllowDeposit());
        assertFalse(oneblock.isFeeEnabled());
        assertEquals(10.0, oneblock.getFeeValue(), 0.001);
    }

    @Test
    public void legacyBankSettingsMigrateFromClans() throws Exception {
        EconomyStorage storage = functionalStorageWithLegacyClanSettings();

        storage.migrateLegacyBankSettingsFromClans();

        ClanBankState state = storage.getBankState("TEST", "survival").orElse(ClanBankState.defaults());
        assertTrue(state.isAllowWithdraw());
        assertFalse(state.isAllowDeposit());
        assertTrue(state.isFeeEnabled());
        assertEquals(42.5, state.getFeeValue(), 0.001);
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
        storage.setBalance("TEST", "survival", 0);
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
    public void compensatingDepositDoesNotOverwriteConcurrentMutation() throws Exception {
        EconomyStorage storage = functionalStorage();
        storage.setBalance("TEST", "survival", 100);

        assertEquals(70, storage.withdraw("TEST", "survival", 30).orElse(0), 0.001);
        assertEquals(90, storage.deposit("TEST", "survival", 20), 0.001);
        assertEquals(120, storage.deposit("TEST", "survival", 30), 0.001);

        assertEquals(120, storage.getBalance("TEST", "survival").orElse(0), 0.001);
    }

    @Test
    public void duplicateLedgerOperationIsRejected() throws Exception {
        EconomyStorage storage = functionalStorage();
        Instant now = Instant.now();

        assertTrue(storage.insertLedgerOperation(new BankLedgerRecord("op-1", "TEST", "survival", "Alice",
                BankLogger.Operation.DEPOSIT, ClanBalanceUpdateEvent.Cause.COMMAND, 50,
                BankLedgerState.PENDING, null, now, now)));
        assertFalse(storage.insertLedgerOperation(new BankLedgerRecord("op-1", "TEST", "survival", "Alice",
                BankLogger.Operation.DEPOSIT, ClanBalanceUpdateEvent.Cause.COMMAND, 50,
                BankLedgerState.PENDING, null, now, now)));
    }

    @Test
    public void ledgerStateTransitionsArePersisted() throws Exception {
        EconomyStorage storage = functionalStorage();
        Instant now = Instant.now();
        storage.insertLedgerOperation(new BankLedgerRecord("op-2", "TEST", "survival", "Alice",
                BankLogger.Operation.WITHDRAW, ClanBalanceUpdateEvent.Cause.COMMAND, 25,
                BankLedgerState.PENDING, null, now, now));

        storage.updateLedgerState("op-2", BankLedgerState.CLAN_APPLIED, null);
        storage.updateLedgerState("op-2", BankLedgerState.FAILED_MANUAL, "vault result is ambiguous");

        BankLedgerRecord record = storage.getLedgerOperation("op-2").orElseThrow(AssertionError::new);
        assertEquals(BankLedgerState.FAILED_MANUAL, record.getState());
        assertEquals("vault result is ambiguous", record.getLastError());
    }

    @Test
    public void firstClaimIsProcessedSecondIsRejected() throws Exception {
        EconomyStorage storage = functionalStorage();
        LocalDate date = LocalDate.of(2026, 7, 2);

        assertFalse(storage.hasClaim("survival", EconomyTaskType.MEMBER_FEE, date, "CLAN:uuid"));
        assertEquals(EconomyClaimResult.CLAIMED,
                storage.tryClaim("survival", EconomyTaskType.MEMBER_FEE, date, "CLAN:uuid"));
        assertTrue(storage.hasClaim("survival", EconomyTaskType.MEMBER_FEE, date, "CLAN:uuid"));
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

    @Test
    public void transactionsAreStoredAndReturnedNewestFirst() throws Exception {
        EconomyStorage storage = functionalStorage();
        Instant now = Instant.now();

        storage.insertTransaction(new BankTransactionRecord(
                "TEST", "survival", "Alice", BankLogger.Operation.DEPOSIT,
                ClanBalanceUpdateEvent.Cause.COMMAND, EconomyResponse.SUCCESS, 50, 0, 50, 100.0, now));
        storage.insertTransaction(new BankTransactionRecord(
                "TEST", "survival", "Bob", BankLogger.Operation.WITHDRAW,
                ClanBalanceUpdateEvent.Cause.COMMAND, EconomyResponse.SUCCESS, 10, 50, 40, 90.0,
                now.plus(1, ChronoUnit.MINUTES)));
        storage.insertTransaction(new BankTransactionRecord(
                "OTHER", "survival", "Carol", BankLogger.Operation.DEPOSIT,
                ClanBalanceUpdateEvent.Cause.COMMAND, EconomyResponse.SUCCESS, 5, 0, 5, 5.0, now));

        assertEquals(2, storage.countTransactions("TEST", "survival", EconomyResponse.SUCCESS));

        List<BankTransactionRecord> page = storage.getTransactions(
                "TEST", "survival", 0, 10, EconomyResponse.SUCCESS);
        assertEquals(2, page.size());
        assertEquals("Bob", page.get(0).getOperatorName());
        assertEquals(50, page.get(0).getBalanceBefore(), 0.001);
        assertEquals(40, page.get(0).getBalanceAfter(), 0.001);
        assertEquals("Alice", page.get(1).getOperatorName());
        assertEquals(0, page.get(1).getBalanceBefore(), 0.001);
    }

    @Test
    public void deleteOlderThanRemovesOnlyMatchingEconomyGroup() throws Exception {
        EconomyStorage storage = functionalStorage();
        Instant old = Instant.now().minus(100, ChronoUnit.DAYS);
        Instant recent = Instant.now();

        storage.insertTransaction(new BankTransactionRecord(
                "TEST", "survival", "Alice", BankLogger.Operation.DEPOSIT,
                ClanBalanceUpdateEvent.Cause.COMMAND, EconomyResponse.SUCCESS, 1, 0, 1, 1.0, old));
        storage.insertTransaction(new BankTransactionRecord(
                "TEST", "oneblock", "Alice", BankLogger.Operation.DEPOSIT,
                ClanBalanceUpdateEvent.Cause.COMMAND, EconomyResponse.SUCCESS, 2, 0, 2, 2.0, old));
        storage.insertTransaction(new BankTransactionRecord(
                "TEST", "survival", "Bob", BankLogger.Operation.DEPOSIT,
                ClanBalanceUpdateEvent.Cause.COMMAND, EconomyResponse.SUCCESS, 3, 1, 3, 3.0, recent));

        int deleted = storage.deleteOlderThan("survival", Instant.now().minus(90, ChronoUnit.DAYS));
        assertEquals(1, deleted);
        assertEquals(1, storage.countTransactions("TEST", "survival", EconomyResponse.SUCCESS));
        assertEquals(1, storage.countTransactions("TEST", "oneblock", EconomyResponse.SUCCESS));
    }

    private EconomyStorage storage(boolean mysql) {
        return new EconomyStorage(new TestBackend(null, mysql, "sc_"));
    }

    private EconomyStorage functionalStorage() throws Exception {
        return functionalStorageWithLegacyClanSettings();
    }

    private EconomyStorage functionalStorageWithLegacyClanSettings() throws Exception {
        Class.forName("org.sqlite.JDBC");
        Connection connection = DriverManager.getConnection("jdbc:sqlite::memory:");

        try (Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE sc_clans (`tag` TEXT NOT NULL, `balance` REAL NOT NULL, "
                    + "`fee_enabled` INTEGER NOT NULL, `fee_value` REAL NOT NULL, `flags` TEXT NOT NULL)");
            statement.execute("INSERT INTO sc_clans (`tag`, `balance`, `fee_enabled`, `fee_value`, `flags`) "
                    + "VALUES ('TEST', 500, 1, 42.5, '{\"allowWithdraw\":true,\"allowDeposit\":false}')");
        }

        EconomyStorage storage = new EconomyStorage(new TestBackend(connection, false, "sc_"));
        storage.createTables();
        storage.setBalance("TEST", "survival", 500);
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

        @Override
        public boolean existsColumn(String table, String column) {
            if (connection == null) {
                return false;
            }
            try (Statement statement = connection.createStatement();
                 ResultSet result = statement.executeQuery("PRAGMA table_info(`" + table + "`)")) {
                while (result.next()) {
                    if (column.equalsIgnoreCase(result.getString("name"))) {
                        return true;
                    }
                }
            } catch (Exception ignored) {
            }
            return false;
        }

        @Override
        public void execute(String sql) {
            if (connection == null) {
                return;
            }
            try (Statement statement = connection.createStatement()) {
                statement.execute(sql);
            } catch (Exception ex) {
                throw new IllegalStateException("Unable to execute SQL: " + sql, ex);
            }
        }
    }
}

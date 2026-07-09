package net.sacredlabyrinth.phaed.simpleclans.economy;

import net.sacredlabyrinth.phaed.simpleclans.EconomyResponse;
import net.sacredlabyrinth.phaed.simpleclans.events.ClanBalanceUpdateEvent;
import net.sacredlabyrinth.phaed.simpleclans.loggers.BankLogger;
import net.sacredlabyrinth.phaed.simpleclans.Flags;
import net.sacredlabyrinth.phaed.simpleclans.managers.StorageManager;
import org.jetbrains.annotations.NotNull;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

public final class EconomyStorage {

    interface Backend {
        Connection getConnection();

        String getTableName(String name);

        boolean isUsingMysql();

        boolean existsColumn(String table, String column);

        void execute(String sql);
    }

    private final Backend backend;

    public EconomyStorage(StorageManager storageManager) {
        this(new StorageManagerBackend(storageManager));
    }

    EconomyStorage(Backend backend) {
        this.backend = backend;
    }

    public void createTables() {
        try (Statement statement = connection().createStatement()) {
            for (String ddl : createTableStatements(backend.isUsingMysql())) {
                statement.execute(ddl);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to create clan economy tables", ex);
        }
        migrateBankSettingsColumns();
        migrateBankTransactionColumns();
    }

    public void migrateBankTransactionColumns() {
        String table = bankTransactionsTable();
        if (!backend.existsColumn(table, "balance_before")) {
            backend.execute("ALTER TABLE `" + table + "` ADD COLUMN `balance_before` "
                    + (backend.isUsingMysql() ? "double(64,2) NOT NULL DEFAULT 0" : "REAL NOT NULL DEFAULT 0"));
        }
    }

    public boolean insertLedgerOperation(@NotNull BankLedgerRecord record) {
        String sql = "INSERT INTO `" + bankOperationLedgerTable() + "` (`operation_id`, `tag`, `economy_group`, "
                + "`operator_name`, `operation`, `cause`, `amount`, `state`, `last_error`, `created_at`, `updated_at`) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, record.getOperationId());
            statement.setString(2, record.getTag());
            statement.setString(3, record.getEconomyGroup());
            statement.setString(4, record.getOperatorName());
            statement.setString(5, record.getOperation().name());
            statement.setString(6, record.getCause().name());
            statement.setDouble(7, record.getAmount());
            statement.setString(8, record.getState().name());
            statement.setString(9, record.getLastError());
            setInstant(statement, 10, record.getCreatedAt());
            setInstant(statement, 11, record.getUpdatedAt());
            statement.executeUpdate();
            return true;
        } catch (SQLException ex) {
            if (isDuplicateKey(ex)) {
                return false;
            }
            throw new IllegalStateException("Unable to insert bank ledger operation", ex);
        }
    }

    public void updateLedgerState(@NotNull String operationId, @NotNull BankLedgerState state, String lastError) {
        String sql = "UPDATE `" + bankOperationLedgerTable() + "` SET `state` = ?, `last_error` = ?, `updated_at` = ? "
                + "WHERE `operation_id` = ?";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, state.name());
            statement.setString(2, lastError);
            setInstant(statement, 3, Instant.now());
            statement.setString(4, operationId);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to update bank ledger operation", ex);
        }
    }

    public @NotNull Optional<BankLedgerRecord> getLedgerOperation(@NotNull String operationId) {
        String sql = "SELECT `operation_id`, `tag`, `economy_group`, `operator_name`, `operation`, `cause`, "
                + "`amount`, `state`, `last_error`, `created_at`, `updated_at` "
                + "FROM `" + bankOperationLedgerTable() + "` WHERE `operation_id` = ?";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, operationId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                return Optional.of(readLedger(result));
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to read bank ledger operation", ex);
        }
    }

    public @NotNull List<BankLedgerRecord> getLedgerOperationsByStates(@NotNull BankLedgerState... states) {
        List<BankLedgerRecord> records = new ArrayList<>();
        if (states.length == 0) {
            return records;
        }
        StringBuilder placeholders = new StringBuilder();
        for (int i = 0; i < states.length; i++) {
            if (i > 0) {
                placeholders.append(", ");
            }
            placeholders.append('?');
        }
        String sql = "SELECT `operation_id`, `tag`, `economy_group`, `operator_name`, `operation`, `cause`, "
                + "`amount`, `state`, `last_error`, `created_at`, `updated_at` "
                + "FROM `" + bankOperationLedgerTable() + "` WHERE `state` IN (" + placeholders + ") "
                + "ORDER BY `created_at` ASC";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            for (int i = 0; i < states.length; i++) {
                statement.setString(i + 1, states[i].name());
            }
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    records.add(readLedger(result));
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to read bank ledger operations", ex);
        }
        return records;
    }

    public void migrateBankSettingsColumns() {
        String table = clanBanksTable();
        if (!backend.existsColumn(table, "allow_withdraw")) {
            backend.execute("ALTER TABLE `" + table + "` ADD COLUMN `allow_withdraw` "
                    + (backend.isUsingMysql() ? "tinyint(1) NOT NULL DEFAULT 0" : "INTEGER NOT NULL DEFAULT 0"));
        }
        if (!backend.existsColumn(table, "allow_deposit")) {
            backend.execute("ALTER TABLE `" + table + "` ADD COLUMN `allow_deposit` "
                    + (backend.isUsingMysql() ? "tinyint(1) NOT NULL DEFAULT 1" : "INTEGER NOT NULL DEFAULT 1"));
        }
        if (!backend.existsColumn(table, "fee_enabled")) {
            backend.execute("ALTER TABLE `" + table + "` ADD COLUMN `fee_enabled` "
                    + (backend.isUsingMysql() ? "tinyint(1) NOT NULL DEFAULT 0" : "INTEGER NOT NULL DEFAULT 0"));
        }
        if (!backend.existsColumn(table, "fee_value")) {
            backend.execute("ALTER TABLE `" + table + "` ADD COLUMN `fee_value` "
                    + (backend.isUsingMysql() ? "double(64,2) NOT NULL DEFAULT 0" : "REAL NOT NULL DEFAULT 0"));
        }
        if (!backend.existsColumn(table, "settings_migrated")) {
            backend.execute("ALTER TABLE `" + table + "` ADD COLUMN `settings_migrated` "
                    + (backend.isUsingMysql() ? "tinyint(1) NOT NULL DEFAULT 0" : "INTEGER NOT NULL DEFAULT 0"));
        }
    }

    public void migrateLegacyBankSettingsFromClans() {
        if (!backend.existsColumn(clanBanksTable(), "settings_migrated")) {
            return;
        }
        String sql = "SELECT `tag`, `fee_enabled`, `fee_value`, `flags` FROM `" + clansTable() + "`";
        try (PreparedStatement statement = connection().prepareStatement(sql);
             ResultSet clans = statement.executeQuery()) {
            while (clans.next()) {
                String tag = clans.getString("tag");
                boolean feeEnabled = clans.getBoolean("fee_enabled");
                double feeValue = clans.getDouble("fee_value");
                Flags flags = new Flags(clans.getString("flags"));
                boolean allowWithdraw = flags.getBoolean("allowWithdraw", false);
                boolean allowDeposit = flags.getBoolean("allowDeposit", true);
                copyLegacySettingsToBankRows(tag, allowWithdraw, allowDeposit, feeEnabled, feeValue);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to migrate legacy bank settings", ex);
        }
    }

    private void copyLegacySettingsToBankRows(String tag, boolean allowWithdraw, boolean allowDeposit,
                                              boolean feeEnabled, double feeValue) throws SQLException {
        String sql = "UPDATE `" + clanBanksTable() + "` SET `allow_withdraw` = ?, `allow_deposit` = ?, "
                + "`fee_enabled` = ?, `fee_value` = ?, `settings_migrated` = 1 "
                + "WHERE `tag` = ? AND `settings_migrated` = 0";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setInt(1, allowWithdraw ? 1 : 0);
            statement.setInt(2, allowDeposit ? 1 : 0);
            statement.setInt(3, feeEnabled ? 1 : 0);
            statement.setDouble(4, feeValue);
            statement.setString(5, tag);
            statement.executeUpdate();
        }
    }

    @NotNull
    public Optional<ClanBankState> getBankState(@NotNull String tag, @NotNull String economyGroup) {
        String sql = "SELECT `balance`, `allow_withdraw`, `allow_deposit`, `fee_enabled`, `fee_value` "
                + "FROM `" + clanBanksTable() + "` WHERE `tag` = ? AND `economy_group` = ?";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, tag);
            statement.setString(2, economyGroup);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                return ClanBankState.fromResultSet(result);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to read clan bank state", ex);
        }
    }

    public void updateBankSettings(@NotNull String tag, @NotNull String economyGroup,
                                   boolean allowWithdraw, boolean allowDeposit,
                                   boolean feeEnabled, double feeValue) {
        ensureBankRow(tag, economyGroup);
        String sql = "UPDATE `" + clanBanksTable() + "` SET `allow_withdraw` = ?, `allow_deposit` = ?, "
                + "`fee_enabled` = ?, `fee_value` = ?, `settings_migrated` = 1 "
                + "WHERE `tag` = ? AND `economy_group` = ?";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setInt(1, allowWithdraw ? 1 : 0);
            statement.setInt(2, allowDeposit ? 1 : 0);
            statement.setInt(3, feeEnabled ? 1 : 0);
            statement.setDouble(4, feeValue);
            statement.setString(5, tag);
            statement.setString(6, economyGroup);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to update clan bank settings", ex);
        }
    }

    public void migrateLegacyBalancesIfEmpty(String economyGroup) {
        if (countBankRows() > 0) {
            return;
        }
        String sql = "INSERT INTO `" + clanBanksTable() + "` (`tag`, `economy_group`, `balance`) "
                + "SELECT `tag`, ?, `balance` FROM `" + clansTable() + "`";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, economyGroup);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to migrate legacy clan balances", ex);
        }
    }

    public OptionalDouble getBalance(String tag, String economyGroup) {
        String sql = "SELECT `balance` FROM `" + clanBanksTable() + "` WHERE `tag` = ? AND `economy_group` = ?";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, tag);
            statement.setString(2, economyGroup);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? OptionalDouble.of(result.getDouble("balance")) : OptionalDouble.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to read clan bank balance", ex);
        }
    }

    public double deposit(String tag, String economyGroup, double amount) {
        if (backend.isUsingMysql()) {
            String sql = "INSERT INTO `" + clanBanksTable() + "` (`tag`, `economy_group`, `balance`) VALUES (?, ?, ?) "
                    + "ON DUPLICATE KEY UPDATE `balance` = `balance` + ?";
            try (PreparedStatement statement = connection().prepareStatement(sql)) {
                statement.setString(1, tag);
                statement.setString(2, economyGroup);
                statement.setDouble(3, amount);
                statement.setDouble(4, amount);
                statement.executeUpdate();
            } catch (SQLException ex) {
                throw new IllegalStateException("Unable to deposit to clan bank", ex);
            }
        } else {
            String sql = "INSERT INTO `" + clanBanksTable() + "` (`tag`, `economy_group`, `balance`) VALUES (?, ?, ?) "
                    + "ON CONFLICT(`tag`, `economy_group`) DO UPDATE SET `balance` = `balance` + ?";
            try (PreparedStatement statement = connection().prepareStatement(sql)) {
                statement.setString(1, tag);
                statement.setString(2, economyGroup);
                statement.setDouble(3, amount);
                statement.setDouble(4, amount);
                statement.executeUpdate();
            } catch (SQLException ex) {
                throw new IllegalStateException("Unable to deposit to clan bank", ex);
            }
        }
        return getBalance(tag, economyGroup).orElse(amount);
    }

    public OptionalDouble withdraw(String tag, String economyGroup, double amount) {
        String sql = "UPDATE `" + clanBanksTable() + "` SET `balance` = `balance` - ? "
                + "WHERE `tag` = ? AND `economy_group` = ? AND `balance` >= ?";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setDouble(1, amount);
            statement.setString(2, tag);
            statement.setString(3, economyGroup);
            statement.setDouble(4, amount);
            if (statement.executeUpdate() != 1) {
                return OptionalDouble.empty();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to withdraw from clan bank", ex);
        }
        return getBalance(tag, economyGroup);
    }

    public void setBalance(String tag, String economyGroup, double balance) {
        if (backend.isUsingMysql()) {
            String sql = "INSERT INTO `" + clanBanksTable() + "` (`tag`, `economy_group`, `balance`) VALUES (?, ?, ?) "
                    + "ON DUPLICATE KEY UPDATE `balance` = ?";
            try (PreparedStatement statement = connection().prepareStatement(sql)) {
                statement.setString(1, tag);
                statement.setString(2, economyGroup);
                statement.setDouble(3, balance);
                statement.setDouble(4, balance);
                statement.executeUpdate();
            } catch (SQLException ex) {
                throw new IllegalStateException("Unable to set clan bank balance", ex);
            }
        } else {
            String sql = "INSERT INTO `" + clanBanksTable() + "` (`tag`, `economy_group`, `balance`) VALUES (?, ?, ?) "
                    + "ON CONFLICT(`tag`, `economy_group`) DO UPDATE SET `balance` = ?";
            try (PreparedStatement statement = connection().prepareStatement(sql)) {
                statement.setString(1, tag);
                statement.setString(2, economyGroup);
                statement.setDouble(3, balance);
                statement.setDouble(4, balance);
                statement.executeUpdate();
            } catch (SQLException ex) {
                throw new IllegalStateException("Unable to set clan bank balance", ex);
            }
        }
    }

    public void ensureBankRow(String tag, String economyGroup) {
        if (getBalance(tag, economyGroup).isPresent()) {
            return;
        }
        if (backend.isUsingMysql()) {
            String sql = "INSERT IGNORE INTO `" + clanBanksTable() + "` (`tag`, `economy_group`, `balance`, "
                    + "`allow_withdraw`, `allow_deposit`, `fee_enabled`, `fee_value`, `settings_migrated`) "
                    + "VALUES (?, ?, 0, 0, 1, 0, 0, 1)";
            try (PreparedStatement statement = connection().prepareStatement(sql)) {
                statement.setString(1, tag);
                statement.setString(2, economyGroup);
                statement.executeUpdate();
            } catch (SQLException ex) {
                throw new IllegalStateException("Unable to ensure clan bank row", ex);
            }
        } else {
            String sql = "INSERT OR IGNORE INTO `" + clanBanksTable() + "` (`tag`, `economy_group`, `balance`, "
                    + "`allow_withdraw`, `allow_deposit`, `fee_enabled`, `fee_value`, `settings_migrated`) "
                    + "VALUES (?, ?, 0, 0, 1, 0, 0, 1)";
            try (PreparedStatement statement = connection().prepareStatement(sql)) {
                statement.setString(1, tag);
                statement.setString(2, economyGroup);
                statement.executeUpdate();
            } catch (SQLException ex) {
                throw new IllegalStateException("Unable to ensure clan bank row", ex);
            }
        }
    }

    public void insertTransaction(@NotNull BankTransactionRecord record) {
        String sql = "INSERT INTO `" + bankTransactionsTable() + "` (`tag`, `economy_group`, `operator_name`, "
                + "`operation`, `cause`, `response`, `amount`, `balance_before`, `balance_after`, `operator_balance`, `created_at`) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, record.getTag());
            statement.setString(2, record.getEconomyGroup());
            statement.setString(3, record.getOperatorName());
            statement.setString(4, record.getOperation().name());
            statement.setString(5, record.getCause().name());
            statement.setString(6, record.getResponse().name());
            statement.setDouble(7, record.getAmount());
            statement.setDouble(8, record.getBalanceBefore());
            statement.setDouble(9, record.getBalanceAfter());
            if (record.getOperatorBalance() == null) {
                statement.setNull(10, java.sql.Types.DOUBLE);
            } else {
                statement.setDouble(10, record.getOperatorBalance());
            }
            if (backend.isUsingMysql()) {
                statement.setTimestamp(11, Timestamp.from(record.getCreatedAt()));
            } else {
                statement.setString(11, record.getCreatedAt().toString());
            }
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to insert bank transaction", ex);
        }
    }

    public @NotNull List<BankTransactionRecord> getTransactions(@NotNull String tag, @NotNull String economyGroup,
                                                                int offset, int limit,
                                                                @NotNull EconomyResponse response) {
        String sql = "SELECT `id`, `tag`, `economy_group`, `operator_name`, `operation`, `cause`, `response`, "
                + "`amount`, `balance_before`, `balance_after`, `operator_balance`, `created_at` FROM `" + bankTransactionsTable() + "` "
                + "WHERE `tag` = ? AND `economy_group` = ? AND `response` = ? "
                + "ORDER BY `created_at` DESC, `id` DESC LIMIT ? OFFSET ?";
        List<BankTransactionRecord> records = new ArrayList<>();
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, tag);
            statement.setString(2, economyGroup);
            statement.setString(3, response.name());
            statement.setInt(4, limit);
            statement.setInt(5, offset);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    records.add(readTransaction(result));
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to read bank transactions", ex);
        }
        return records;
    }

    public int countTransactions(@NotNull String tag, @NotNull String economyGroup, @NotNull EconomyResponse response) {
        String sql = "SELECT COUNT(*) AS total FROM `" + bankTransactionsTable() + "` "
                + "WHERE `tag` = ? AND `economy_group` = ? AND `response` = ?";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, tag);
            statement.setString(2, economyGroup);
            statement.setString(3, response.name());
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getInt("total") : 0;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to count bank transactions", ex);
        }
    }

    public int deleteOlderThan(@NotNull String economyGroup, @NotNull Instant cutoff) {
        String sql = "DELETE FROM `" + bankTransactionsTable() + "` WHERE `economy_group` = ? AND `created_at` < ?";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, economyGroup);
            if (backend.isUsingMysql()) {
                statement.setTimestamp(2, Timestamp.from(cutoff));
            } else {
                statement.setString(2, cutoff.toString());
            }
            return statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to delete old bank transactions", ex);
        }
    }

    public EconomyClaimResult tryClaim(String economyGroup, EconomyTaskType type, LocalDate date, String subjectKey) {
        String sql = "INSERT INTO `" + economyClaimsTable() + "` (`economy_group`, `task_type`, `claim_date`, `subject_key`) VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, economyGroup);
            statement.setString(2, type.name());
            statement.setString(3, date.toString());
            statement.setString(4, subjectKey);
            statement.executeUpdate();
            return EconomyClaimResult.CLAIMED;
        } catch (SQLException ex) {
            if (isDuplicateKey(ex)) {
                return EconomyClaimResult.ALREADY_CLAIMED;
            }
            throw new IllegalStateException("Unable to claim economy task", ex);
        }
    }

    public boolean hasClaim(String economyGroup, EconomyTaskType type, LocalDate date, String subjectKey) {
        String sql = "SELECT 1 FROM `" + economyClaimsTable() + "` "
                + "WHERE `economy_group` = ? AND `task_type` = ? AND `claim_date` = ? AND `subject_key` = ?";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, economyGroup);
            statement.setString(2, type.name());
            statement.setString(3, date.toString());
            statement.setString(4, subjectKey);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to read economy task claim", ex);
        }
    }

    String[] createTableStatements(boolean mysql) {
        return mysql ? mysqlCreateTableStatements() : sqliteCreateTableStatements();
    }

    private String[] mysqlCreateTableStatements() {
        return new String[]{
                "CREATE TABLE IF NOT EXISTS `" + clanBanksTable() + "` ("
                        + " `tag` varchar(25) NOT NULL,"
                        + " `economy_group` varchar(64) NOT NULL,"
                        + " `balance` double(64,2) NOT NULL DEFAULT 0,"
                        + " `allow_withdraw` tinyint(1) NOT NULL DEFAULT 0,"
                        + " `allow_deposit` tinyint(1) NOT NULL DEFAULT 1,"
                        + " `fee_enabled` tinyint(1) NOT NULL DEFAULT 0,"
                        + " `fee_value` double(64,2) NOT NULL DEFAULT 0,"
                        + " `settings_migrated` tinyint(1) NOT NULL DEFAULT 0,"
                        + " PRIMARY KEY (`tag`, `economy_group`)"
                        + ");",
                "CREATE TABLE IF NOT EXISTS `" + economyClaimsTable() + "` ("
                        + " `id` bigint(20) NOT NULL auto_increment,"
                        + " `economy_group` varchar(64) NOT NULL,"
                        + " `task_type` varchar(16) NOT NULL,"
                        + " `claim_date` varchar(10) NOT NULL,"
                        + " `subject_key` varchar(128) NOT NULL,"
                        + " PRIMARY KEY (`id`),"
                        + " UNIQUE KEY `uq_sc_economy_claim` (`economy_group`, `task_type`, `claim_date`, `subject_key`)"
                        + ");",
                "CREATE TABLE IF NOT EXISTS `" + bankTransactionsTable() + "` ("
                        + " `id` bigint(20) NOT NULL auto_increment,"
                        + " `tag` varchar(25) NOT NULL,"
                        + " `economy_group` varchar(64) NOT NULL,"
                        + " `operator_name` varchar(64) NOT NULL,"
                        + " `operation` varchar(16) NOT NULL,"
                        + " `cause` varchar(16) NOT NULL,"
                        + " `response` varchar(16) NOT NULL,"
                        + " `amount` double(64,2) NOT NULL,"
                        + " `balance_before` double(64,2) NOT NULL DEFAULT 0,"
                        + " `balance_after` double(64,2) NOT NULL,"
                        + " `operator_balance` double(64,2) DEFAULT NULL,"
                        + " `created_at` datetime NOT NULL,"
                        + " PRIMARY KEY (`id`),"
                        + " KEY `idx_sc_bank_tx_clan` (`tag`, `economy_group`, `created_at`)"
                        + ");",
                "CREATE TABLE IF NOT EXISTS `" + bankOperationLedgerTable() + "` ("
                        + " `operation_id` varchar(191) NOT NULL,"
                        + " `tag` varchar(25) NOT NULL,"
                        + " `economy_group` varchar(64) NOT NULL,"
                        + " `operator_name` varchar(64) NOT NULL,"
                        + " `operation` varchar(16) NOT NULL,"
                        + " `cause` varchar(32) NOT NULL,"
                        + " `amount` double(64,2) NOT NULL,"
                        + " `state` varchar(24) NOT NULL,"
                        + " `last_error` text DEFAULT NULL,"
                        + " `created_at` datetime NOT NULL,"
                        + " `updated_at` datetime NOT NULL,"
                        + " PRIMARY KEY (`operation_id`),"
                        + " KEY `idx_sc_bank_ledger_state` (`state`, `created_at`),"
                        + " KEY `idx_sc_bank_ledger_clan` (`tag`, `economy_group`, `created_at`)"
                        + ");"
        };
    }

    private String[] sqliteCreateTableStatements() {
        return new String[]{
                "CREATE TABLE IF NOT EXISTS `" + clanBanksTable() + "` ("
                        + " `tag` TEXT NOT NULL,"
                        + " `economy_group` TEXT NOT NULL,"
                        + " `balance` REAL NOT NULL DEFAULT 0,"
                        + " `allow_withdraw` INTEGER NOT NULL DEFAULT 0,"
                        + " `allow_deposit` INTEGER NOT NULL DEFAULT 1,"
                        + " `fee_enabled` INTEGER NOT NULL DEFAULT 0,"
                        + " `fee_value` REAL NOT NULL DEFAULT 0,"
                        + " `settings_migrated` INTEGER NOT NULL DEFAULT 0,"
                        + " PRIMARY KEY (`tag`, `economy_group`)"
                        + ");",
                "CREATE TABLE IF NOT EXISTS `" + economyClaimsTable() + "` ("
                        + " `id` INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + " `economy_group` TEXT NOT NULL,"
                        + " `task_type` TEXT NOT NULL,"
                        + " `claim_date` TEXT NOT NULL,"
                        + " `subject_key` TEXT NOT NULL"
                        + ");",
                "CREATE UNIQUE INDEX IF NOT EXISTS `uq_sc_economy_claim` ON `" + economyClaimsTable()
                        + "` (`economy_group`, `task_type`, `claim_date`, `subject_key`);",
                "CREATE TABLE IF NOT EXISTS `" + bankTransactionsTable() + "` ("
                        + " `id` INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + " `tag` TEXT NOT NULL,"
                        + " `economy_group` TEXT NOT NULL,"
                        + " `operator_name` TEXT NOT NULL,"
                        + " `operation` TEXT NOT NULL,"
                        + " `cause` TEXT NOT NULL,"
                        + " `response` TEXT NOT NULL,"
                        + " `amount` REAL NOT NULL,"
                        + " `balance_before` REAL NOT NULL DEFAULT 0,"
                        + " `balance_after` REAL NOT NULL,"
                        + " `operator_balance` REAL DEFAULT NULL,"
                        + " `created_at` TEXT NOT NULL"
                        + ");",
                "CREATE INDEX IF NOT EXISTS `idx_sc_bank_tx_clan` ON `" + bankTransactionsTable()
                        + "` (`tag`, `economy_group`, `created_at`);",
                "CREATE TABLE IF NOT EXISTS `" + bankOperationLedgerTable() + "` ("
                        + " `operation_id` TEXT NOT NULL PRIMARY KEY,"
                        + " `tag` TEXT NOT NULL,"
                        + " `economy_group` TEXT NOT NULL,"
                        + " `operator_name` TEXT NOT NULL,"
                        + " `operation` TEXT NOT NULL,"
                        + " `cause` TEXT NOT NULL,"
                        + " `amount` REAL NOT NULL,"
                        + " `state` TEXT NOT NULL,"
                        + " `last_error` TEXT DEFAULT NULL,"
                        + " `created_at` TEXT NOT NULL,"
                        + " `updated_at` TEXT NOT NULL"
                        + ");",
                "CREATE INDEX IF NOT EXISTS `idx_sc_bank_ledger_state` ON `" + bankOperationLedgerTable()
                        + "` (`state`, `created_at`);",
                "CREATE INDEX IF NOT EXISTS `idx_sc_bank_ledger_clan` ON `" + bankOperationLedgerTable()
                        + "` (`tag`, `economy_group`, `created_at`);"
        };
    }

    private BankTransactionRecord readTransaction(ResultSet result) throws SQLException {
        Double operatorBalance = result.getObject("operator_balance") == null
                ? null : result.getDouble("operator_balance");
        return new BankTransactionRecord(
                result.getLong("id"),
                result.getString("tag"),
                result.getString("economy_group"),
                result.getString("operator_name"),
                BankLogger.Operation.valueOf(result.getString("operation")),
                ClanBalanceUpdateEvent.Cause.valueOf(result.getString("cause")),
                EconomyResponse.valueOf(result.getString("response")),
                result.getDouble("amount"),
                result.getDouble("balance_before"),
                result.getDouble("balance_after"),
                operatorBalance,
                readCreatedAt(result)
        );
    }

    private BankLedgerRecord readLedger(ResultSet result) throws SQLException {
        return new BankLedgerRecord(
                result.getString("operation_id"),
                result.getString("tag"),
                result.getString("economy_group"),
                result.getString("operator_name"),
                BankLogger.Operation.valueOf(result.getString("operation")),
                ClanBalanceUpdateEvent.Cause.valueOf(result.getString("cause")),
                result.getDouble("amount"),
                BankLedgerState.valueOf(result.getString("state")),
                result.getString("last_error"),
                readInstant(result, "created_at"),
                readInstant(result, "updated_at")
        );
    }

    private Instant readCreatedAt(ResultSet result) throws SQLException {
        return readInstant(result, "created_at");
    }

    private Instant readInstant(ResultSet result, String column) throws SQLException {
        if (backend.isUsingMysql()) {
            Timestamp createdAt = result.getTimestamp(column);
            return createdAt != null ? createdAt.toInstant() : Instant.EPOCH;
        }
        String value = result.getString(column);
        if (value == null || value.isEmpty()) {
            return Instant.EPOCH;
        }
        return Instant.parse(value);
    }

    private void setInstant(PreparedStatement statement, int index, Instant instant) throws SQLException {
        if (backend.isUsingMysql()) {
            statement.setTimestamp(index, Timestamp.from(instant));
        } else {
            statement.setString(index, instant.toString());
        }
    }

    private int countBankRows() {
        String sql = "SELECT COUNT(*) AS total FROM `" + clanBanksTable() + "`";
        try (PreparedStatement statement = connection().prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            return result.next() ? result.getInt("total") : 0;
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to count clan bank rows", ex);
        }
    }

    private boolean isDuplicateKey(SQLException ex) {
        String state = ex.getSQLState();
        if (state != null && (state.startsWith("23") || "23000".equals(state))) {
            return true;
        }
        String message = ex.getMessage();
        return message != null && (message.contains("UNIQUE constraint failed")
                || message.contains("Duplicate entry")
                || message.contains("constraint failed"));
    }

    private Connection connection() {
        return backend.getConnection();
    }

    private String clanBanksTable() {
        return backend.getTableName("clan_banks");
    }

    private String economyClaimsTable() {
        return backend.getTableName("economy_claims");
    }

    private String clansTable() {
        return backend.getTableName("clans");
    }

    private String bankTransactionsTable() {
        return backend.getTableName("bank_transactions");
    }

    private String bankOperationLedgerTable() {
        return backend.getTableName("bank_operation_ledger");
    }

    private static final class StorageManagerBackend implements Backend {
        private final StorageManager storageManager;

        private StorageManagerBackend(StorageManager storageManager) {
            this.storageManager = storageManager;
        }

        @Override
        public Connection getConnection() {
            return storageManager.getConnection();
        }

        @Override
        public String getTableName(String name) {
            return storageManager.getTableName(name);
        }

        @Override
        public boolean isUsingMysql() {
            return storageManager.isUsingMysql();
        }

        @Override
        public boolean existsColumn(String table, String column) {
            return storageManager.existsColumn(table, column);
        }

        @Override
        public void execute(String sql) {
            storageManager.executeSql(sql);
        }
    }
}

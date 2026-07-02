package net.sacredlabyrinth.phaed.simpleclans.economy;

import net.sacredlabyrinth.phaed.simpleclans.managers.StorageManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.OptionalDouble;

public final class EconomyStorage {

    interface Backend {
        Connection getConnection();

        String getTableName(String name);

        boolean isUsingMysql();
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
            String sql = "INSERT IGNORE INTO `" + clanBanksTable() + "` (`tag`, `economy_group`, `balance`) VALUES (?, ?, 0)";
            try (PreparedStatement statement = connection().prepareStatement(sql)) {
                statement.setString(1, tag);
                statement.setString(2, economyGroup);
                statement.executeUpdate();
            } catch (SQLException ex) {
                throw new IllegalStateException("Unable to ensure clan bank row", ex);
            }
        } else {
            String sql = "INSERT OR IGNORE INTO `" + clanBanksTable() + "` (`tag`, `economy_group`, `balance`) VALUES (?, ?, 0)";
            try (PreparedStatement statement = connection().prepareStatement(sql)) {
                statement.setString(1, tag);
                statement.setString(2, economyGroup);
                statement.executeUpdate();
            } catch (SQLException ex) {
                throw new IllegalStateException("Unable to ensure clan bank row", ex);
            }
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

    String[] createTableStatements(boolean mysql) {
        return mysql ? mysqlCreateTableStatements() : sqliteCreateTableStatements();
    }

    private String[] mysqlCreateTableStatements() {
        return new String[]{
                "CREATE TABLE IF NOT EXISTS `" + clanBanksTable() + "` ("
                        + " `tag` varchar(25) NOT NULL,"
                        + " `economy_group` varchar(64) NOT NULL,"
                        + " `balance` double(64,2) NOT NULL DEFAULT 0,"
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
                        + ");"
        };
    }

    private String[] sqliteCreateTableStatements() {
        return new String[]{
                "CREATE TABLE IF NOT EXISTS `" + clanBanksTable() + "` ("
                        + " `tag` TEXT NOT NULL,"
                        + " `economy_group` TEXT NOT NULL,"
                        + " `balance` REAL NOT NULL DEFAULT 0,"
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
                        + "` (`economy_group`, `task_type`, `claim_date`, `subject_key`);"
        };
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
    }
}

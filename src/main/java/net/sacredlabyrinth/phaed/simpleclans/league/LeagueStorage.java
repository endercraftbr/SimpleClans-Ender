package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.managers.StorageManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class LeagueStorage {

    interface Backend {
        Connection getConnection();

        String getTableName(String name);

        boolean isUsingMysql();
    }

    private final Backend backend;

    public LeagueStorage(StorageManager storageManager) {
        this(new StorageManagerBackend(storageManager));
    }

    LeagueStorage(Backend backend) {
        this.backend = backend;
    }

    public void createTables() {
        try (Statement statement = connection().createStatement()) {
            for (String ddl : createTableStatements(backend.isUsingMysql())) {
                statement.execute(ddl);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to create clan league tables", ex);
        }
    }

    public LeaguePeriod findPeriodBySlug(String slug) {
        String sql = "SELECT * FROM `" + periodsTable() + "` WHERE `slug` = ?";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, slug);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? readPeriod(result) : null;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find league period by slug", ex);
        }
    }

    public LeaguePeriod findCurrentMonthly(LocalDateTime now) {
        String sql = "SELECT * FROM `" + periodsTable() + "` WHERE `type` = ? AND `starts_at` <= ? AND `ends_at` > ? AND `status` = ? LIMIT 1";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, LeaguePeriodType.MONTHLY.name());
            statement.setTimestamp(2, timestamp(now));
            statement.setTimestamp(3, timestamp(now));
            statement.setString(4, LeaguePeriodStatus.ACTIVE.name());
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? readPeriod(result) : null;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find current monthly league period", ex);
        }
    }

    public LeaguePeriod findActiveSeason(LocalDateTime now) {
        String sql = "SELECT * FROM `" + periodsTable() + "` WHERE `type` = ? AND `starts_at` <= ? AND `ends_at` > ? AND `status` = ? LIMIT 1";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, LeaguePeriodType.SEASON.name());
            statement.setTimestamp(2, timestamp(now));
            statement.setTimestamp(3, timestamp(now));
            statement.setString(4, LeaguePeriodStatus.ACTIVE.name());
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? readPeriod(result) : null;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find active season", ex);
        }
    }

    public List<LeaguePeriod> findOverlappingSeasons(LocalDateTime start, LocalDateTime end) {
        String sql = "SELECT * FROM `" + periodsTable() + "` WHERE `type` = ? AND `starts_at` < ? AND `ends_at` > ?";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, LeaguePeriodType.SEASON.name());
            statement.setTimestamp(2, timestamp(end));
            statement.setTimestamp(3, timestamp(start));
            return readPeriods(statement);
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find overlapping seasons", ex);
        }
    }

    public LeaguePeriod insertPeriod(LeaguePeriod period) {
        String sql = "INSERT INTO `" + periodsTable() + "` (`type`, `slug`, `display_name`, `starts_at`, `ends_at`, `status`, `closed_at`, `closed_by`, `rewards_executed`, `created_at`, `created_by`) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, period.getType().name());
            statement.setString(2, period.getSlug());
            statement.setString(3, period.getDisplayName());
            statement.setTimestamp(4, timestamp(period.getStartsAt()));
            statement.setTimestamp(5, timestamp(period.getEndsAt()));
            statement.setString(6, period.getStatus().name());
            setTimestamp(statement, 7, period.getClosedAt());
            statement.setString(8, period.getClosedBy());
            statement.setBoolean(9, period.isRewardsExecuted());
            statement.setTimestamp(10, timestamp(period.getCreatedAt()));
            statement.setString(11, period.getCreatedBy());
            statement.executeUpdate();
            return withId(period, generatedId(statement));
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to insert league period", ex);
        }
    }

    public void updatePeriodStatus(long periodId, LeaguePeriodStatus status, LocalDateTime closedAt, String closedBy) {
        String sql = "UPDATE `" + periodsTable() + "` SET `status` = ?, `closed_at` = ?, `closed_by` = ? WHERE `id` = ?";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, status.name());
            setTimestamp(statement, 2, closedAt);
            statement.setString(3, closedBy);
            statement.setLong(4, periodId);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to update league period status", ex);
        }
    }

    public void markRewardsExecuted(long periodId) {
        String sql = "UPDATE `" + periodsTable() + "` SET `rewards_executed` = ? WHERE `id` = ?";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setBoolean(1, true);
            statement.setLong(2, periodId);
            statement.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to mark league rewards executed", ex);
        }
    }

    public List<LeaguePeriod> findExpiredOpenPeriods(LocalDateTime now) {
        String sql = "SELECT * FROM `" + periodsTable() + "` WHERE `ends_at` <= ? AND `status` <> ?";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setTimestamp(1, timestamp(now));
            statement.setString(2, LeaguePeriodStatus.CLOSED.name());
            return readPeriods(statement);
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find expired league periods", ex);
        }
    }

    public List<LeaguePeriod> findScheduledSeasons(LocalDateTime now) {
        String sql = "SELECT * FROM `" + periodsTable() + "` WHERE `type` = ? AND `status` = ? AND `starts_at` <= ?";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, LeaguePeriodType.SEASON.name());
            statement.setString(2, LeaguePeriodStatus.SCHEDULED.name());
            statement.setTimestamp(3, timestamp(now));
            return readPeriods(statement);
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find scheduled league seasons", ex);
        }
    }

    public List<LeaguePeriod> findClosedPeriods(LeaguePeriodType type, int limit) {
        String sql = "SELECT * FROM `" + periodsTable() + "` WHERE `type` = ? AND `status` = ? ORDER BY `ends_at` DESC LIMIT ?";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, type.name());
            statement.setString(2, LeaguePeriodStatus.CLOSED.name());
            statement.setInt(3, limit);
            return readPeriods(statement);
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find closed league periods", ex);
        }
    }

    public List<LeaguePeriod> findRecentPeriods(int limit) {
        String sql = "SELECT * FROM `" + periodsTable() + "` ORDER BY `starts_at` DESC LIMIT ?";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setInt(1, limit);
            return readPeriods(statement);
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find recent league periods", ex);
        }
    }

    public LeaguePointEntry insertPointEntry(LeaguePointEntry entry) {
        String sql = "INSERT INTO `" + entriesTable() + "` (`period_id`, `clan_tag`, `clan_name_snapshot`, `points_delta`, `reason`, `operation`, `created_at`, `created_by`, `server_name`) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, entry.getPeriodId());
            statement.setString(2, entry.getClanTag());
            statement.setString(3, entry.getClanNameSnapshot());
            statement.setInt(4, entry.getPointsDelta());
            statement.setString(5, entry.getReason());
            statement.setString(6, entry.getOperation().name());
            statement.setTimestamp(7, timestamp(entry.getCreatedAt()));
            statement.setString(8, entry.getCreatedBy());
            statement.setString(9, entry.getServerName());
            statement.executeUpdate();
            return withId(entry, generatedId(statement));
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to insert league point entry", ex);
        }
    }

    public List<LeaguePointEntry> findPointEntries(long periodId) {
        String sql = "SELECT * FROM `" + entriesTable() + "` WHERE `period_id` = ? ORDER BY `created_at` ASC, `id` ASC";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setLong(1, periodId);
            return readPointEntries(statement);
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find league point entries", ex);
        }
    }

    public List<LeaguePointEntry> findPointEntries(long periodId, String clanTag) {
        String sql = "SELECT * FROM `" + entriesTable() + "` WHERE `period_id` = ? AND `clan_tag` = ? ORDER BY `created_at` ASC, `id` ASC";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setLong(1, periodId);
            statement.setString(2, clanTag);
            return readPointEntries(statement);
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find clan league point entries", ex);
        }
    }

    public int sumPointsDelta(long periodId, String clanTag) {
        String sql = "SELECT COALESCE(SUM(`points_delta`), 0) FROM `" + entriesTable()
                + "` WHERE `period_id` = ? AND `clan_tag` = ?";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setLong(1, periodId);
            statement.setString(2, clanTag);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return result.getInt(1);
                }
                return 0;
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to sum clan league point entries", ex);
        }
    }

    public List<LeaguePointEntry> findAuditEntries(String clanTag, String periodSlug) {
        String sql = "SELECT e.* FROM `" + entriesTable() + "` e JOIN `" + periodsTable() + "` p ON p.`id` = e.`period_id` "
                + "WHERE (? IS NULL OR e.`clan_tag` = ?) AND (? IS NULL OR p.`slug` = ?) ORDER BY e.`created_at` DESC, e.`id` DESC";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, clanTag);
            statement.setString(2, clanTag);
            statement.setString(3, periodSlug);
            statement.setString(4, periodSlug);
            return readPointEntries(statement);
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find league audit entries", ex);
        }
    }

    public LeagueRewardRun insertRewardRun(LeagueRewardRun run) {
        String sql = "INSERT INTO `" + rewardRunsTable() + "` (`period_id`, `position`, `clan_tag`, `target`, `recipient_key`, `player_uuid`, `player_name`, `command`, `status`, `success_key`, `error`, `server_name`, `executed_at`) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, run.getPeriodId());
            statement.setInt(2, run.getPosition());
            statement.setString(3, run.getClanTag());
            statement.setString(4, run.getTarget().name());
            statement.setString(5, run.getRecipientKey());
            statement.setString(6, run.getPlayerUuid() == null ? null : run.getPlayerUuid().toString());
            statement.setString(7, run.getPlayerName());
            statement.setString(8, run.getCommand());
            statement.setString(9, run.getStatus().name());
            statement.setString(10, run.getSuccessKey());
            statement.setString(11, run.getError());
            statement.setString(12, run.getServerName());
            statement.setTimestamp(13, timestamp(run.getExecutedAt()));
            statement.executeUpdate();
            return withId(run, generatedId(statement));
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to insert league reward run", ex);
        }
    }

    public boolean successKeyExists(String successKey) {
        String sql = "SELECT `id` FROM `" + rewardRunsTable() + "` WHERE `success_key` = ? LIMIT 1";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setString(1, successKey);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to check league reward success key", ex);
        }
    }

    public List<LeagueRewardRun> findRewardRuns(long periodId) {
        String sql = "SELECT * FROM `" + rewardRunsTable() + "` WHERE `period_id` = ? ORDER BY `executed_at` DESC, `id` DESC";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setLong(1, periodId);
            return readRewardRuns(statement);
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find league reward runs", ex);
        }
    }

    public List<LeagueRewardRun> findFailedRewardRuns(long periodId) {
        String sql = "SELECT * FROM `" + rewardRunsTable() + "` WHERE `period_id` = ? AND `status` = ? ORDER BY `executed_at` DESC, `id` DESC";
        try (PreparedStatement statement = connection().prepareStatement(sql)) {
            statement.setLong(1, periodId);
            statement.setString(2, LeagueRewardRunStatus.FAILED.name());
            return readRewardRuns(statement);
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find failed league reward runs", ex);
        }
    }

    String[] createTableStatements(boolean mysql) {
        return mysql ? mysqlCreateTableStatements() : sqliteCreateTableStatements();
    }

    private String[] mysqlCreateTableStatements() {
        return new String[]{
                "CREATE TABLE IF NOT EXISTS `" + periodsTable() + "` ("
                        + " `id` bigint(20) NOT NULL auto_increment,"
                        + " `type` varchar(16) NOT NULL,"
                        + " `slug` varchar(64) NOT NULL,"
                        + " `display_name` varchar(255) NOT NULL,"
                        + " `starts_at` datetime NOT NULL,"
                        + " `ends_at` datetime NOT NULL,"
                        + " `status` varchar(16) NOT NULL,"
                        + " `closed_at` datetime NULL,"
                        + " `closed_by` varchar(64) NULL,"
                        + " `rewards_executed` tinyint(1) default '0',"
                        + " `created_at` datetime NOT NULL,"
                        + " `created_by` varchar(64) NOT NULL,"
                        + " PRIMARY KEY (`id`),"
                        + " UNIQUE KEY `uq_sc_league_period_slug` (`slug`),"
                        + " KEY `idx_sc_league_period_status` (`status`)"
                        + ");",
                "CREATE TABLE IF NOT EXISTS `" + entriesTable() + "` ("
                        + " `id` bigint(20) NOT NULL auto_increment,"
                        + " `period_id` bigint(20) NOT NULL,"
                        + " `clan_tag` varchar(25) NOT NULL,"
                        + " `clan_name_snapshot` varchar(100) NOT NULL,"
                        + " `points_delta` int(11) NOT NULL,"
                        + " `reason` varchar(255) NOT NULL,"
                        + " `operation` varchar(16) NOT NULL,"
                        + " `created_at` datetime NOT NULL,"
                        + " `created_by` varchar(64) NOT NULL,"
                        + " `server_name` varchar(64) NOT NULL,"
                        + " PRIMARY KEY (`id`),"
                        + " KEY `idx_sc_league_entries_period` (`period_id`),"
                        + " KEY `idx_sc_league_entries_clan` (`clan_tag`)"
                        + ");",
                "CREATE TABLE IF NOT EXISTS `" + rewardRunsTable() + "` ("
                        + " `id` bigint(20) NOT NULL auto_increment,"
                        + " `period_id` bigint(20) NOT NULL,"
                        + " `position` int(11) NOT NULL,"
                        + " `clan_tag` varchar(25) NOT NULL,"
                        + " `target` varchar(16) NOT NULL,"
                        + " `recipient_key` varchar(128) NOT NULL,"
                        + " `player_uuid` varchar(36) NULL,"
                        + " `player_name` varchar(16) NULL,"
                        + " `command` text NOT NULL,"
                        + " `status` varchar(16) NOT NULL,"
                        + " `success_key` varchar(512) NULL,"
                        + " `error` text NULL,"
                        + " `server_name` varchar(64) NOT NULL,"
                        + " `executed_at` datetime NOT NULL,"
                        + " PRIMARY KEY (`id`),"
                        + " KEY `idx_sc_league_rewards_period` (`period_id`),"
                        + " KEY `idx_sc_league_rewards_status` (`status`),"
                        + " UNIQUE KEY `uq_sc_league_reward_success` (`success_key`)"
                        + ");"
        };
    }

    private String[] sqliteCreateTableStatements() {
        return new String[]{
                "CREATE TABLE IF NOT EXISTS `" + periodsTable() + "` ("
                        + " `id` INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + " `type` TEXT NOT NULL,"
                        + " `slug` TEXT NOT NULL UNIQUE,"
                        + " `display_name` TEXT NOT NULL,"
                        + " `starts_at` datetime NOT NULL,"
                        + " `ends_at` datetime NOT NULL,"
                        + " `status` TEXT NOT NULL,"
                        + " `closed_at` datetime NULL,"
                        + " `closed_by` TEXT NULL,"
                        + " `rewards_executed` INTEGER default 0,"
                        + " `created_at` datetime NOT NULL,"
                        + " `created_by` TEXT NOT NULL"
                        + ");",
                "CREATE INDEX IF NOT EXISTS `idx_sc_league_period_status` ON `" + periodsTable() + "` (`status`);",
                "CREATE TABLE IF NOT EXISTS `" + entriesTable() + "` ("
                        + " `id` INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + " `period_id` INTEGER NOT NULL,"
                        + " `clan_tag` TEXT NOT NULL,"
                        + " `clan_name_snapshot` TEXT NOT NULL,"
                        + " `points_delta` INTEGER NOT NULL,"
                        + " `reason` TEXT NOT NULL,"
                        + " `operation` TEXT NOT NULL,"
                        + " `created_at` datetime NOT NULL,"
                        + " `created_by` TEXT NOT NULL,"
                        + " `server_name` TEXT NOT NULL"
                        + ");",
                "CREATE INDEX IF NOT EXISTS `idx_sc_league_entries_period` ON `" + entriesTable() + "` (`period_id`);",
                "CREATE INDEX IF NOT EXISTS `idx_sc_league_entries_clan` ON `" + entriesTable() + "` (`clan_tag`);",
                "CREATE TABLE IF NOT EXISTS `" + rewardRunsTable() + "` ("
                        + " `id` INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + " `period_id` INTEGER NOT NULL,"
                        + " `position` INTEGER NOT NULL,"
                        + " `clan_tag` TEXT NOT NULL,"
                        + " `target` TEXT NOT NULL,"
                        + " `recipient_key` TEXT NOT NULL,"
                        + " `player_uuid` TEXT NULL,"
                        + " `player_name` TEXT NULL,"
                        + " `command` TEXT NOT NULL,"
                        + " `status` TEXT NOT NULL,"
                        + " `success_key` TEXT NULL,"
                        + " `error` TEXT NULL,"
                        + " `server_name` TEXT NOT NULL,"
                        + " `executed_at` datetime NOT NULL"
                        + ");",
                "CREATE INDEX IF NOT EXISTS `idx_sc_league_rewards_period` ON `" + rewardRunsTable() + "` (`period_id`);",
                "CREATE INDEX IF NOT EXISTS `idx_sc_league_rewards_status` ON `" + rewardRunsTable() + "` (`status`);",
                "CREATE UNIQUE INDEX IF NOT EXISTS `uq_sc_league_reward_success` ON `" + rewardRunsTable() + "` (`success_key`);"
        };
    }

    private List<LeaguePeriod> readPeriods(PreparedStatement statement) throws SQLException {
        List<LeaguePeriod> periods = new ArrayList<>();
        try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                periods.add(readPeriod(result));
            }
        }
        return periods;
    }

    private LeaguePeriod readPeriod(ResultSet result) throws SQLException {
        return new LeaguePeriod(result.getLong("id"), LeaguePeriodType.valueOf(result.getString("type")),
                result.getString("slug"), result.getString("display_name"), dateTime(result, "starts_at"),
                dateTime(result, "ends_at"), LeaguePeriodStatus.valueOf(result.getString("status")),
                dateTime(result, "closed_at"), result.getString("closed_by"), result.getBoolean("rewards_executed"),
                dateTime(result, "created_at"), result.getString("created_by"));
    }

    private List<LeaguePointEntry> readPointEntries(PreparedStatement statement) throws SQLException {
        List<LeaguePointEntry> entries = new ArrayList<>();
        try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                entries.add(new LeaguePointEntry(result.getLong("id"), result.getLong("period_id"),
                        result.getString("clan_tag"), result.getString("clan_name_snapshot"),
                        result.getInt("points_delta"), result.getString("reason"),
                        LeagueOperation.valueOf(result.getString("operation")), dateTime(result, "created_at"),
                        result.getString("created_by"), result.getString("server_name")));
            }
        }
        return entries;
    }

    private List<LeagueRewardRun> readRewardRuns(PreparedStatement statement) throws SQLException {
        List<LeagueRewardRun> runs = new ArrayList<>();
        try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                String uuid = result.getString("player_uuid");
                runs.add(new LeagueRewardRun(result.getLong("id"), result.getLong("period_id"),
                        result.getInt("position"), result.getString("clan_tag"),
                        LeagueRewardTarget.valueOf(result.getString("target")),
                        result.getString("recipient_key"), uuid == null ? null : UUID.fromString(uuid),
                        result.getString("player_name"), result.getString("command"),
                        LeagueRewardRunStatus.valueOf(result.getString("status")),
                        result.getString("success_key"), result.getString("error"),
                        result.getString("server_name"), dateTime(result, "executed_at")));
            }
        }
        return runs;
    }

    private LeaguePeriod withId(LeaguePeriod period, long id) {
        return new LeaguePeriod(id, period.getType(), period.getSlug(), period.getDisplayName(),
                period.getStartsAt(), period.getEndsAt(), period.getStatus(), period.getClosedAt(),
                period.getClosedBy(), period.isRewardsExecuted(), period.getCreatedAt(), period.getCreatedBy());
    }

    private LeaguePointEntry withId(LeaguePointEntry entry, long id) {
        return new LeaguePointEntry(id, entry.getPeriodId(), entry.getClanTag(), entry.getClanNameSnapshot(),
                entry.getPointsDelta(), entry.getReason(), entry.getOperation(), entry.getCreatedAt(),
                entry.getCreatedBy(), entry.getServerName());
    }

    private LeagueRewardRun withId(LeagueRewardRun run, long id) {
        return new LeagueRewardRun(id, run.getPeriodId(), run.getPosition(), run.getClanTag(), run.getTarget(),
                run.getRecipientKey(), run.getPlayerUuid(), run.getPlayerName(), run.getCommand(),
                run.getStatus(), run.getSuccessKey(), run.getError(), run.getServerName(), run.getExecutedAt());
    }

    private long generatedId(PreparedStatement statement) throws SQLException {
        try (ResultSet keys = statement.getGeneratedKeys()) {
            return keys.next() ? keys.getLong(1) : 0L;
        }
    }

    private void setTimestamp(PreparedStatement statement, int index, LocalDateTime value) throws SQLException {
        if (value == null) {
            statement.setTimestamp(index, null);
        } else {
            statement.setTimestamp(index, timestamp(value));
        }
    }

    private Timestamp timestamp(LocalDateTime value) {
        return Timestamp.valueOf(value);
    }

    private LocalDateTime dateTime(ResultSet result, String column) throws SQLException {
        Timestamp timestamp = result.getTimestamp(column);
        return timestamp == null ? null : timestamp.toLocalDateTime();
    }

    private Connection connection() {
        return backend.getConnection();
    }

    private String periodsTable() {
        return backend.getTableName("league_periods");
    }

    private String entriesTable() {
        return backend.getTableName("league_point_entries");
    }

    private String rewardRunsTable() {
        return backend.getTableName("league_reward_runs");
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

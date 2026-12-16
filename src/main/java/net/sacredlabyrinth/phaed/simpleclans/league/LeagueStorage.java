package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsRequest;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsResult;
import net.sacredlabyrinth.phaed.simpleclans.managers.StorageManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class LeagueStorage {

    interface Backend {
        Connection openConnection() throws SQLException;

        String getTableName(String name);

        boolean isUsingMysql();

        boolean closesConnections();
    }

    private final Backend backend;

    public LeagueStorage(StorageManager storageManager) {
        this(new StorageManagerBackend(storageManager));
    }

    LeagueStorage(Backend backend) {
        this.backend = backend;
    }

    public void createTables() {
        try {
            Connection connection = borrowConnection();
            try (Statement statement = connection.createStatement()) {
                for (String ddl : createTableStatements(backend.isUsingMysql())) {
                    statement.execute(ddl);
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to create clan league tables", ex);
        } finally {
            releaseBorrowedConnection();
        }
    }

    public LeaguePeriod findPeriodBySlug(String slug) {
        String sql = "SELECT * FROM `" + periodsTable() + "` WHERE `slug` = ?";
        return queryPeriod(sql, slug);
    }

    public LeaguePeriod findCurrentMonthly(LocalDateTime now) {
        String sql = "SELECT * FROM `" + periodsTable() + "` WHERE `type` = ? AND `starts_at` <= ? AND `ends_at` > ? AND `status` = ? LIMIT 1";
        try {
            return withConnection(new ConnectionCallback<LeaguePeriod>() {
                @Override
                public LeaguePeriod execute(Connection connection) throws SQLException {
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        statement.setString(1, LeaguePeriodType.MONTHLY.name());
                        statement.setTimestamp(2, timestamp(now));
                        statement.setTimestamp(3, timestamp(now));
                        statement.setString(4, LeaguePeriodStatus.ACTIVE.name());
                        try (ResultSet result = statement.executeQuery()) {
                            return result.next() ? readPeriod(result) : null;
                        }
                    }
                }
            });
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find current monthly league period", ex);
        }
    }

    public LeaguePeriod findActiveSeason(LocalDateTime now) {
        String sql = "SELECT * FROM `" + periodsTable() + "` WHERE `type` = ? AND `starts_at` <= ? AND `ends_at` > ? AND `status` = ? LIMIT 1";
        try {
            return withConnection(new ConnectionCallback<LeaguePeriod>() {
                @Override
                public LeaguePeriod execute(Connection connection) throws SQLException {
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        statement.setString(1, LeaguePeriodType.SEASON.name());
                        statement.setTimestamp(2, timestamp(now));
                        statement.setTimestamp(3, timestamp(now));
                        statement.setString(4, LeaguePeriodStatus.ACTIVE.name());
                        try (ResultSet result = statement.executeQuery()) {
                            return result.next() ? readPeriod(result) : null;
                        }
                    }
                }
            });
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find active season", ex);
        }
    }

    public List<LeaguePeriod> findOverlappingSeasons(LocalDateTime start, LocalDateTime end) {
        String sql = "SELECT * FROM `" + periodsTable() + "` WHERE `type` = ? AND `starts_at` < ? AND `ends_at` > ?";
        try {
            return withConnection(new ConnectionCallback<List<LeaguePeriod>>() {
                @Override
                public List<LeaguePeriod> execute(Connection connection) throws SQLException {
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        statement.setString(1, LeaguePeriodType.SEASON.name());
                        statement.setTimestamp(2, timestamp(end));
                        statement.setTimestamp(3, timestamp(start));
                        return readPeriods(statement);
                    }
                }
            });
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find overlapping seasons", ex);
        }
    }

    public LeaguePeriod insertPeriod(LeaguePeriod period) {
        String sql = "INSERT INTO `" + periodsTable() + "` (`type`, `slug`, `display_name`, `starts_at`, `ends_at`, `status`, `closed_at`, `closed_by`, `created_at`, `created_by`) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try {
            return withConnection(new ConnectionCallback<LeaguePeriod>() {
                @Override
                public LeaguePeriod execute(Connection connection) throws SQLException {
                    try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                        statement.setString(1, period.getType().name());
                        statement.setString(2, period.getSlug());
                        statement.setString(3, period.getDisplayName());
                        statement.setTimestamp(4, timestamp(period.getStartsAt()));
                        statement.setTimestamp(5, timestamp(period.getEndsAt()));
                        statement.setString(6, period.getStatus().name());
                        setTimestamp(statement, 7, period.getClosedAt());
                        statement.setString(8, period.getClosedBy());
                        statement.setTimestamp(9, timestamp(period.getCreatedAt()));
                        statement.setString(10, period.getCreatedBy());
                        statement.executeUpdate();
                        return withId(period, generatedId(statement));
                    }
                }
            });
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to insert league period", ex);
        }
    }

    public void updatePeriodStatus(long periodId, LeaguePeriodStatus status, LocalDateTime closedAt, String closedBy) {
        String sql = "UPDATE `" + periodsTable() + "` SET `status` = ?, `closed_at` = ?, `closed_by` = ? WHERE `id` = ?";
        try {
            withConnection(new ConnectionCallback<Void>() {
                @Override
                public Void execute(Connection connection) throws SQLException {
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        statement.setString(1, status.name());
                        setTimestamp(statement, 2, closedAt);
                        statement.setString(3, closedBy);
                        statement.setLong(4, periodId);
                        statement.executeUpdate();
                    }
                    return null;
                }
            });
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to update league period status", ex);
        }
    }

    public List<LeaguePeriod> findExpiredOpenPeriods(LocalDateTime now) {
        String sql = "SELECT * FROM `" + periodsTable() + "` WHERE `ends_at` <= ? AND `status` <> ?";
        try {
            return withConnection(new ConnectionCallback<List<LeaguePeriod>>() {
                @Override
                public List<LeaguePeriod> execute(Connection connection) throws SQLException {
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        statement.setTimestamp(1, timestamp(now));
                        statement.setString(2, LeaguePeriodStatus.CLOSED.name());
                        return readPeriods(statement);
                    }
                }
            });
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find expired league periods", ex);
        }
    }

    public List<LeaguePeriod> findScheduledSeasons(LocalDateTime now) {
        String sql = "SELECT * FROM `" + periodsTable() + "` WHERE `type` = ? AND `status` = ? AND `starts_at` <= ?";
        try {
            return withConnection(new ConnectionCallback<List<LeaguePeriod>>() {
                @Override
                public List<LeaguePeriod> execute(Connection connection) throws SQLException {
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        statement.setString(1, LeaguePeriodType.SEASON.name());
                        statement.setString(2, LeaguePeriodStatus.SCHEDULED.name());
                        statement.setTimestamp(3, timestamp(now));
                        return readPeriods(statement);
                    }
                }
            });
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find scheduled league seasons", ex);
        }
    }

    public List<LeaguePeriod> findClosedPeriods(LeaguePeriodType type, int limit) {
        String sql = "SELECT * FROM `" + periodsTable() + "` WHERE `type` = ? AND `status` = ? ORDER BY `ends_at` DESC LIMIT ?";
        try {
            return withConnection(new ConnectionCallback<List<LeaguePeriod>>() {
                @Override
                public List<LeaguePeriod> execute(Connection connection) throws SQLException {
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        statement.setString(1, type.name());
                        statement.setString(2, LeaguePeriodStatus.CLOSED.name());
                        statement.setInt(3, limit);
                        return readPeriods(statement);
                    }
                }
            });
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find closed league periods", ex);
        }
    }

    public List<LeaguePeriod> findRecentPeriods(int limit) {
        String sql = "SELECT * FROM `" + periodsTable() + "` ORDER BY `starts_at` DESC LIMIT ?";
        try {
            return withConnection(new ConnectionCallback<List<LeaguePeriod>>() {
                @Override
                public List<LeaguePeriod> execute(Connection connection) throws SQLException {
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        statement.setInt(1, limit);
                        return readPeriods(statement);
                    }
                }
            });
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find recent league periods", ex);
        }
    }

    public LeaguePointsResult applyPointsTransaction(LeaguePointsRequest request, List<LeaguePeriod> periods,
                                                      String canonicalGroupName, String serverId) {
        if (periods.isEmpty()) {
            return LeaguePointsResult.rejected("league.period.not.found");
        }
        try {
            return withConnection(new ConnectionCallback<LeaguePointsResult>() {
                @Override
                public LeaguePointsResult execute(Connection connection) throws SQLException {
                    synchronized (transactionLock(connection)) {
                        connection.setAutoCommit(false);
                        try {
                            List<LeaguePointEntry> existing = findByOperationKey(connection, periods, request.getOperationKey());
                            if (!existing.isEmpty()) {
                                LeaguePointsResult result = compareExisting(existing, request, periods);
                                connection.rollback();
                                return result;
                            }
                            List<LeaguePointEntry> inserted = insertForAllPeriods(connection, request, periods,
                                    canonicalGroupName, serverId);
                            connection.commit();
                            return LeaguePointsResult.applied(inserted);
                        } catch (SQLIntegrityConstraintViolationException duplicate) {
                            connection.rollback();
                            return rereadAndCompare(connection, request, periods);
                        } catch (SQLException ex) {
                            connection.rollback();
                            throw ex;
                        } finally {
                            connection.setAutoCommit(true);
                        }
                    }
                }
            });
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to apply league points transaction", ex);
        }
    }

    public List<LeaguePointEntry> findPointEntries(long periodId) {
        String sql = "SELECT * FROM `" + entriesTable() + "` WHERE `period_id` = ? ORDER BY `created_at` ASC, `id` ASC";
        try {
            return withConnection(new ConnectionCallback<List<LeaguePointEntry>>() {
                @Override
                public List<LeaguePointEntry> execute(Connection connection) throws SQLException {
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        statement.setLong(1, periodId);
                        return readPointEntries(statement);
                    }
                }
            });
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find league point entries", ex);
        }
    }

    public List<LeaguePointEntry> findPointEntries(long periodId, String groupId, long clanId) {
        String sql = "SELECT * FROM `" + entriesTable() + "` WHERE `period_id` = ? AND `clan_group_id` = ? AND `clan_id` = ? ORDER BY `created_at` ASC, `id` ASC";
        try {
            return withConnection(new ConnectionCallback<List<LeaguePointEntry>>() {
                @Override
                public List<LeaguePointEntry> execute(Connection connection) throws SQLException {
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        statement.setLong(1, periodId);
                        statement.setString(2, groupId);
                        statement.setLong(3, clanId);
                        return readPointEntries(statement);
                    }
                }
            });
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find clan league point entries", ex);
        }
    }

    public int sumPointsDelta(long periodId, String groupId, long clanId) {
        String sql = "SELECT COALESCE(SUM(`points_delta`), 0) FROM `" + entriesTable()
                + "` WHERE `period_id` = ? AND `clan_group_id` = ? AND `clan_id` = ?";
        try {
            return withConnection(new ConnectionCallback<Integer>() {
                @Override
                public Integer execute(Connection connection) throws SQLException {
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        statement.setLong(1, periodId);
                        statement.setString(2, groupId);
                        statement.setLong(3, clanId);
                        try (ResultSet result = statement.executeQuery()) {
                            return result.next() ? result.getInt(1) : 0;
                        }
                    }
                }
            });
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to sum clan league point entries", ex);
        }
    }

    public List<LeaguePointEntry> findAuditEntries(String groupId, long clanId, String periodSlug) {
        String sql = "SELECT e.* FROM `" + entriesTable() + "` e JOIN `" + periodsTable() + "` p ON p.`id` = e.`period_id` "
                + "WHERE (? IS NULL OR (e.`clan_group_id` = ? AND e.`clan_id` = ?)) AND (? IS NULL OR p.`slug` = ?) "
                + "ORDER BY e.`created_at` DESC, e.`id` DESC";
        try {
            return withConnection(new ConnectionCallback<List<LeaguePointEntry>>() {
                @Override
                public List<LeaguePointEntry> execute(Connection connection) throws SQLException {
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        statement.setString(1, groupId);
                        statement.setString(2, groupId);
                        statement.setLong(3, clanId);
                        statement.setString(4, periodSlug);
                        statement.setString(5, periodSlug);
                        return readPointEntries(statement);
                    }
                }
            });
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find league audit entries", ex);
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
                        + " `created_at` datetime NOT NULL,"
                        + " `created_by` varchar(64) NOT NULL,"
                        + " PRIMARY KEY (`id`),"
                        + " UNIQUE KEY `uq_sc_league_period_slug` (`slug`),"
                        + " KEY `idx_sc_league_period_status` (`status`)"
                        + ");",
                "CREATE TABLE IF NOT EXISTS `" + entriesTable() + "` ("
                        + " `id` bigint(20) NOT NULL auto_increment,"
                        + " `period_id` bigint(20) NOT NULL,"
                        + " `clan_group_id` varchar(64) NOT NULL,"
                        + " `clan_id` bigint(20) NOT NULL,"
                        + " `clan_group_name_snapshot` varchar(100) NOT NULL,"
                        + " `clan_tag_snapshot` varchar(25) NOT NULL,"
                        + " `clan_name_snapshot` varchar(100) NOT NULL,"
                        + " `points_delta` int(11) NOT NULL,"
                        + " `reason` varchar(255) NOT NULL,"
                        + " `operation` varchar(16) NOT NULL,"
                        + " `created_at` datetime NOT NULL,"
                        + " `created_by` varchar(64) NOT NULL,"
                        + " `server_name` varchar(64) NOT NULL,"
                        + " `operation_key` varchar(191) NOT NULL,"
                        + " PRIMARY KEY (`id`),"
                        + " UNIQUE KEY `uq_sc_league_period_operation` (`period_id`,`operation_key`),"
                        + " KEY `idx_sc_league_period_clan` (`period_id`,`clan_group_id`,`clan_id`)"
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
                        + " `created_at` datetime NOT NULL,"
                        + " `created_by` TEXT NOT NULL"
                        + ");",
                "CREATE INDEX IF NOT EXISTS `idx_sc_league_period_status` ON `" + periodsTable() + "` (`status`);",
                "CREATE TABLE IF NOT EXISTS `" + entriesTable() + "` ("
                        + " `id` INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + " `period_id` INTEGER NOT NULL,"
                        + " `clan_group_id` TEXT NOT NULL,"
                        + " `clan_id` INTEGER NOT NULL,"
                        + " `clan_group_name_snapshot` TEXT NOT NULL,"
                        + " `clan_tag_snapshot` TEXT NOT NULL,"
                        + " `clan_name_snapshot` TEXT NOT NULL,"
                        + " `points_delta` INTEGER NOT NULL,"
                        + " `reason` TEXT NOT NULL,"
                        + " `operation` TEXT NOT NULL,"
                        + " `created_at` datetime NOT NULL,"
                        + " `created_by` TEXT NOT NULL,"
                        + " `server_name` TEXT NOT NULL,"
                        + " `operation_key` TEXT NOT NULL,"
                        + " UNIQUE (`period_id`, `operation_key`)"
                        + ");",
                "CREATE INDEX IF NOT EXISTS `idx_sc_league_period_clan` ON `" + entriesTable()
                        + "` (`period_id`, `clan_group_id`, `clan_id`);"
        };
    }

    private List<LeaguePointEntry> findByOperationKey(Connection connection, List<LeaguePeriod> periods,
                                                     String operationKey) throws SQLException {
        if (periods.isEmpty()) {
            return Collections.emptyList();
        }
        StringBuilder sql = new StringBuilder("SELECT * FROM `" + entriesTable() + "` WHERE `operation_key` = ? AND `period_id` IN (");
        for (int i = 0; i < periods.size(); i++) {
            if (i > 0) {
                sql.append(',');
            }
            sql.append('?');
        }
        sql.append(") ORDER BY `period_id` ASC, `id` ASC");
        try (PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            statement.setString(1, operationKey);
            for (int i = 0; i < periods.size(); i++) {
                statement.setLong(i + 2, periods.get(i).getId());
            }
            return readPointEntries(statement);
        }
    }

    private LeaguePointsResult compareExisting(List<LeaguePointEntry> existing, LeaguePointsRequest request,
                                               List<LeaguePeriod> periods) {
        Map<Long, LeaguePointEntry> byPeriod = new HashMap<>();
        for (LeaguePointEntry entry : existing) {
            byPeriod.put(entry.getPeriodId(), entry);
        }
        if (byPeriod.size() != periods.size()) {
            return LeaguePointsResult.conflict("league.points.conflict");
        }
        for (LeaguePeriod period : periods) {
            LeaguePointEntry entry = byPeriod.get(period.getId());
            if (entry == null || !matchesRequest(entry, request, period)) {
                return LeaguePointsResult.conflict("league.points.conflict");
            }
        }
        return LeaguePointsResult.alreadyApplied(existing);
    }

    private LeaguePointsResult rereadAndCompare(Connection connection, LeaguePointsRequest request,
                                                List<LeaguePeriod> periods) throws SQLException {
        List<LeaguePointEntry> existing = findByOperationKey(connection, periods, request.getOperationKey());
        if (existing.isEmpty()) {
            return LeaguePointsResult.conflict("league.points.conflict");
        }
        return compareExisting(existing, request, periods);
    }

    private boolean matchesRequest(LeaguePointEntry entry, LeaguePointsRequest request, LeaguePeriod period) {
        LeagueClanRef clan = request.getClan();
        return entry.getClanGroupId().equals(clan.getGroupId())
                && entry.getClanId() == clan.getClanId()
                && entry.getClanTag().equals(clan.getClanTagSnapshot())
                && entry.getClanNameSnapshot().equals(clan.getClanNameSnapshot())
                && entry.getPointsDelta() == request.getPointsDelta()
                && entry.getOperation() == LeagueOperation.forPeriod(request.getScope(), period.getType(), request.getPointsDelta())
                && entry.getReason().equals(request.getReason())
                && entry.getCreatedBy().equals(request.getCreatedBy())
                && entry.getOperationKey().equals(request.getOperationKey());
    }

    private List<LeaguePointEntry> insertForAllPeriods(Connection connection, LeaguePointsRequest request,
                                                       List<LeaguePeriod> periods, String canonicalGroupName,
                                                       String serverId) throws SQLException {
        String sql = "INSERT INTO `" + entriesTable() + "` (`period_id`, `clan_group_id`, `clan_id`,"
                + " `clan_group_name_snapshot`, `clan_tag_snapshot`, `clan_name_snapshot`, `points_delta`,"
                + " `reason`, `operation`, `created_at`, `created_by`, `server_name`, `operation_key`) VALUES"
                + " (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        List<LeaguePointEntry> inserted = new ArrayList<>();
        LocalDateTime createdAt = LocalDateTime.now();
        LeagueClanRef clan = request.getClan();
        for (LeaguePeriod period : periods) {
            LeagueOperation operation = LeagueOperation.forPeriod(request.getScope(), period.getType(), request.getPointsDelta());
            try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                statement.setLong(1, period.getId());
                statement.setString(2, clan.getGroupId());
                statement.setLong(3, clan.getClanId());
                statement.setString(4, canonicalGroupName);
                statement.setString(5, clan.getClanTagSnapshot());
                statement.setString(6, clan.getClanNameSnapshot());
                statement.setInt(7, request.getPointsDelta());
                statement.setString(8, request.getReason());
                statement.setString(9, operation.name());
                statement.setTimestamp(10, timestamp(createdAt));
                statement.setString(11, request.getCreatedBy());
                statement.setString(12, serverId);
                statement.setString(13, request.getOperationKey());
                statement.executeUpdate();
                inserted.add(new LeaguePointEntry(generatedId(statement), period.getId(), clan, canonicalGroupName,
                        request.getPointsDelta(), request.getReason(), operation, createdAt, request.getCreatedBy(),
                        serverId, request.getOperationKey()));
            }
        }
        return inserted;
    }

    private LeaguePeriod queryPeriod(String sql, String slug) {
        try {
            return withConnection(new ConnectionCallback<LeaguePeriod>() {
                @Override
                public LeaguePeriod execute(Connection connection) throws SQLException {
                    try (PreparedStatement statement = connection.prepareStatement(sql)) {
                        statement.setString(1, slug);
                        try (ResultSet result = statement.executeQuery()) {
                            return result.next() ? readPeriod(result) : null;
                        }
                    }
                }
            });
        } catch (SQLException ex) {
            throw new IllegalStateException("Unable to find league period by slug", ex);
        }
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
                dateTime(result, "closed_at"), result.getString("closed_by"),
                dateTime(result, "created_at"), result.getString("created_by"));
    }

    private List<LeaguePointEntry> readPointEntries(PreparedStatement statement) throws SQLException {
        List<LeaguePointEntry> entries = new ArrayList<>();
        try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                entries.add(readPointEntry(result));
            }
        }
        return entries;
    }

    private LeaguePointEntry readPointEntry(ResultSet result) throws SQLException {
        LeagueClanRef clan = new LeagueClanRef(result.getString("clan_group_id"), result.getLong("clan_id"),
                result.getString("clan_tag_snapshot"), result.getString("clan_name_snapshot"));
        return new LeaguePointEntry(result.getLong("id"), result.getLong("period_id"), clan,
                result.getString("clan_group_name_snapshot"), result.getInt("points_delta"),
                result.getString("reason"), LeagueOperation.valueOf(result.getString("operation")),
                dateTime(result, "created_at"), result.getString("created_by"), result.getString("server_name"),
                result.getString("operation_key"));
    }

    private LeaguePeriod withId(LeaguePeriod period, long id) {
        return new LeaguePeriod(id, period.getType(), period.getSlug(), period.getDisplayName(),
                period.getStartsAt(), period.getEndsAt(), period.getStatus(), period.getClosedAt(),
                period.getClosedBy(), period.getCreatedAt(), period.getCreatedBy());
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

    private String periodsTable() {
        return backend.getTableName("league_periods");
    }

    private String entriesTable() {
        return backend.getTableName("league_point_entries");
    }

    private Object transactionLock(Connection connection) {
        return backend.closesConnections() ? this : connection;
    }

    private Connection borrowedConnection;

    private Connection borrowConnection() throws SQLException {
        if (borrowedConnection != null) {
            return borrowedConnection;
        }
        borrowedConnection = backend.openConnection();
        return borrowedConnection;
    }

    private void releaseBorrowedConnection() {
        if (borrowedConnection != null && backend.closesConnections()) {
            try {
                borrowedConnection.close();
            } catch (SQLException ignored) {
            }
            borrowedConnection = null;
        }
    }

    private <T> T withConnection(ConnectionCallback<T> callback) throws SQLException {
        boolean nested = borrowedConnection != null;
        Connection connection = nested ? borrowedConnection : backend.openConnection();
        try {
            return callback.execute(connection);
        } finally {
            if (!nested && backend.closesConnections()) {
                connection.close();
            }
        }
    }

    private interface ConnectionCallback<T> {
        T execute(Connection connection) throws SQLException;
    }

    private static final class StorageManagerBackend implements Backend {
        private final StorageManager storageManager;

        private StorageManagerBackend(StorageManager storageManager) {
            this.storageManager = storageManager;
        }

        @Override
        public Connection openConnection() throws SQLException {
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
        public boolean closesConnections() {
            return false;
        }
    }

    static final class TestBackend implements Backend {
        private final boolean mysql;
        private final String prefix;

        TestBackend(boolean mysql, String prefix) {
            this.mysql = mysql;
            this.prefix = prefix;
        }

        @Override
        public Connection openConnection() throws SQLException {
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

        @Override
        public boolean closesConnections() {
            return false;
        }
    }
}

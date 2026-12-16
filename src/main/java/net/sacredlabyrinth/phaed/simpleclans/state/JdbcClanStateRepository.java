package net.sacredlabyrinth.phaed.simpleclans.state;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.jetbrains.annotations.Nullable;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

public final class JdbcClanStateRepository implements ClanStateRepository {

    private final Supplier<Connection> connectionSupplier;
    private final String tablePrefix;
    private final String groupId;
    private final boolean mysql;

    public JdbcClanStateRepository(
            Supplier<Connection> connectionSupplier,
            String tablePrefix,
            String groupId,
            boolean mysql) {
        this.connectionSupplier = connectionSupplier;
        this.tablePrefix = tablePrefix;
        this.groupId = groupId;
        this.mysql = mysql;
    }

    @Override
    public StateCommit mutateClan(ClanStateCommand command) throws SQLException {
        List<StateCommit> commits = mutateClans(Collections.singletonList(command));
        return commits.get(0);
    }

    @Override
    public List<StateCommit> mutateClans(List<ClanStateCommand> commands) throws SQLException {
        if (commands.isEmpty()) {
            return Collections.emptyList();
        }
        List<ClanStateCommand> ordered = new ArrayList<>(commands);
        ordered.sort(Comparator.comparingLong(ClanStateCommand::getClanId));

        Connection connection = connectionSupplier.get();
        boolean ownedConnection = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            List<StateCommit> commits = new ArrayList<>(ordered.size());
            for (ClanStateCommand command : ordered) {
                StateCommit commit = applyClanMutation(connection, command);
                if (!commit.isApplied()) {
                    connection.rollback();
                    return Collections.singletonList(commit);
                }
                commits.add(commit);
            }
            connection.commit();
            return commits;
        } catch (RuntimeException | SQLException ex) {
            connection.rollback();
            if (ex instanceof SQLException) {
                throw (SQLException) ex;
            }
            if (ex.getCause() instanceof SQLException) {
                throw (SQLException) ex.getCause();
            }
            throw ex;
        } finally {
            connection.setAutoCommit(ownedConnection);
        }
    }

    @Override
    public StateCommit mutatePlayer(PlayerStateCommand command) throws SQLException {
        Connection connection = connectionSupplier.get();
        boolean ownedConnection = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            StateCommit commit = applyPlayerMutation(connection, command);
            if (!commit.isApplied()) {
                connection.rollback();
                return commit;
            }
            connection.commit();
            return commit;
        } catch (RuntimeException | SQLException ex) {
            connection.rollback();
            if (ex instanceof SQLException) {
                throw (SQLException) ex;
            }
            if (ex.getCause() instanceof SQLException) {
                throw (SQLException) ex.getCause();
            }
            throw ex;
        } finally {
            connection.setAutoCommit(ownedConnection);
        }
    }

    @Override
    public Optional<ClanStateSnapshot> loadClan(long clanId) throws SQLException {
        Connection connection = connectionSupplier.get();
        return loadClan(connection, clanId, false);
    }

    @Override
    public Optional<PlayerStateSnapshot> loadPlayer(UUID uuid) throws SQLException {
        Connection connection = connectionSupplier.get();
        return loadPlayer(connection, uuid, false);
    }

    @Override
    public List<ClanStateSnapshot> loadAllClans() throws SQLException {
        Connection connection = connectionSupplier.get();
        List<Long> clanIds = new ArrayList<>();
        String sql = "SELECT id FROM `" + clansTable() + "` ORDER BY id";
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                clanIds.add(result.getLong("id"));
            }
        }
        List<ClanStateSnapshot> snapshots = new ArrayList<>(clanIds.size());
        for (Long clanId : clanIds) {
            loadClan(connection, clanId, false).ifPresent(snapshots::add);
        }
        return snapshots;
    }

    @Override
    public List<PlayerStateSnapshot> loadAllPlayers() throws SQLException {
        Connection connection = connectionSupplier.get();
        List<UUID> playerIds = new ArrayList<>();
        String sql = "SELECT uuid FROM `" + playersTable() + "` WHERE uuid IS NOT NULL ORDER BY uuid";
        try (PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                playerIds.add(UUID.fromString(result.getString("uuid")));
            }
        }
        List<PlayerStateSnapshot> snapshots = new ArrayList<>(playerIds.size());
        for (UUID uuid : playerIds) {
            loadPlayer(connection, uuid, false).ifPresent(snapshots::add);
        }
        return snapshots;
    }

    @Override
    public List<OutboxRecord> findUnpublished(int limit) throws SQLException {
        Connection connection = connectionSupplier.get();
        String sql = "SELECT * FROM `" + outboxTable() + "` WHERE published_at IS NULL ORDER BY created_at ASC LIMIT ?";
        List<OutboxRecord> records = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, Math.max(1, limit));
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    records.add(readOutboxRecord(result));
                }
            }
        }
        return records;
    }

    @Override
    public void markPublished(UUID eventId, String streamId) throws SQLException {
        Connection connection = connectionSupplier.get();
        String sql = "UPDATE `" + outboxTable() + "` SET published_at = ?, stream_id = ? WHERE event_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, System.currentTimeMillis());
            statement.setString(2, streamId);
            statement.setString(3, eventId.toString());
            statement.executeUpdate();
        }
    }

    @Override
    public void markPublishFailure(UUID eventId, String error) throws SQLException {
        Connection connection = connectionSupplier.get();
        String sql = "UPDATE `" + outboxTable() + "` SET attempts = attempts + 1, last_error = ? WHERE event_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, error);
            statement.setString(2, eventId.toString());
            statement.executeUpdate();
        }
    }

    private StateCommit applyClanMutation(Connection connection, ClanStateCommand command) throws SQLException {
        StateAggregate aggregate = StateAggregate.clan(command.getClanId());
        long currentVersion = lockClanRow(connection, command.getClanId());
        if (command.getOperation() == ClanStateCommand.Operation.INSERT) {
            if (currentVersion >= 0) {
                return StateCommit.rejected(aggregate, Math.max(currentVersion, 0));
            }
            insertClanRow(connection, command.getSnapshot(), 1L);
            syncRoster(connection, command.getSnapshot());
            ClanStateSnapshot committed = requireSnapshot(loadClan(connection, command.getClanId(), true));
            String payload = ClanStateSnapshot.toJson(committed);
            UUID eventId = insertOutbox(connection, aggregate, 1L, StateEventType.SNAPSHOT, payload);
            return StateCommit.applied(eventId, 1L, aggregate, payload);
        }

        if (currentVersion < 0) {
            return StateCommit.rejected(aggregate, 0L);
        }
        if (currentVersion != command.getExpectedVersion()) {
            return StateCommit.rejected(aggregate, currentVersion);
        }

        if (command.getOperation() == ClanStateCommand.Operation.DELETE) {
            String tag = requireClanTag(connection, command.getClanId());
            deleteClanRow(connection, command.getClanId(), command.getExpectedVersion());
            clearRosterForTag(connection, tag);
            UUID eventId = insertOutbox(connection, aggregate, currentVersion + 1L, StateEventType.DELETE, "{}");
            return StateCommit.applied(eventId, currentVersion + 1L, aggregate, null);
        }

        long newVersion = currentVersion + 1L;
        updateClanRow(connection, command.getSnapshot(), newVersion, command.getExpectedVersion());
        syncRoster(connection, command.getSnapshot());
        ClanStateSnapshot committed = requireSnapshot(loadClan(connection, command.getClanId(), true));
        String payload = ClanStateSnapshot.toJson(committed);
        UUID eventId = insertOutbox(connection, aggregate, newVersion, StateEventType.SNAPSHOT, payload);
        return StateCommit.applied(eventId, newVersion, aggregate, payload);
    }

    private StateCommit applyPlayerMutation(Connection connection, PlayerStateCommand command) throws SQLException {
        StateAggregate aggregate = StateAggregate.player(command.getUuid());
        long currentVersion = lockPlayerRow(connection, command.getUuid());

        if (command.getOperation() == PlayerStateCommand.Operation.INSERT) {
            if (currentVersion >= 0) {
                return StateCommit.rejected(aggregate, Math.max(currentVersion, 0));
            }
            insertPlayerRow(connection, command.getSnapshot(), 1L);
            PlayerStateSnapshot committed = requireSnapshot(loadPlayer(connection, command.getUuid(), true));
            String payload = PlayerStateSnapshot.toJson(committed);
            UUID eventId = insertOutbox(connection, aggregate, 1L, StateEventType.SNAPSHOT, payload);
            return StateCommit.applied(eventId, 1L, aggregate, payload);
        }

        if (currentVersion < 0) {
            return StateCommit.rejected(aggregate, 0L);
        }
        if (currentVersion != command.getExpectedVersion()) {
            return StateCommit.rejected(aggregate, currentVersion);
        }

        if (command.getOperation() == PlayerStateCommand.Operation.DELETE) {
            deletePlayerRow(connection, command.getUuid(), command.getExpectedVersion());
            UUID eventId = insertOutbox(connection, aggregate, currentVersion + 1L, StateEventType.DELETE, "{}");
            return StateCommit.applied(eventId, currentVersion + 1L, aggregate, null);
        }

        long newVersion = currentVersion + 1L;
        updatePlayerRow(connection, command.getSnapshot(), newVersion, command.getExpectedVersion());
        PlayerStateSnapshot committed = requireSnapshot(loadPlayer(connection, command.getUuid(), true));
            String payload = PlayerStateSnapshot.toJson(committed);
        UUID eventId = insertOutbox(connection, aggregate, newVersion, StateEventType.SNAPSHOT, payload);
        return StateCommit.applied(eventId, newVersion, aggregate, payload);
    }

    private Optional<ClanStateSnapshot> loadClan(Connection connection, long clanId, boolean forUpdate) throws SQLException {
        String sql = "SELECT * FROM `" + clansTable() + "` WHERE id = ?" + forUpdateSuffix(forUpdate);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, clanId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                String tag = nullToEmpty(result.getString("tag"));
                List<ClanMemberSnapshot> roster = loadRoster(connection, tag, forUpdate);
                ClanStateSnapshot snapshot = new ClanStateSnapshot(
                        result.getLong("id"),
                        result.getBoolean("verified"),
                        tag,
                        nullToEmpty(result.getString("color_tag")),
                        nullToEmpty(result.getString("name")),
                        nullToEmpty(result.getString("description")),
                        result.getBoolean("friendly_fire"),
                        result.getLong("founded"),
                        result.getLong("last_used"),
                        nullToEmpty(result.getString("packed_allies")),
                        nullToEmpty(result.getString("packed_rivals")),
                        nullToEmpty(result.getString("packed_bb")),
                        nullToEmpty(result.getString("flags")),
                        result.getInt("fee_enabled") == 1,
                        result.getDouble("fee_value"),
                        nullToEmpty(result.getString("ranks")),
                        nullToEmpty(result.getString("banner")),
                        result.getLong("state_version"),
                        roster);
                return Optional.of(snapshot);
            }
        }
    }

    private Optional<PlayerStateSnapshot> loadPlayer(Connection connection, UUID uuid, boolean forUpdate) throws SQLException {
        String sql = "SELECT * FROM `" + playersTable() + "` WHERE uuid = ?" + forUpdateSuffix(forUpdate);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                return Optional.of(new PlayerStateSnapshot(
                        uuid,
                        nullToEmpty(result.getString("name")),
                        result.getBoolean("friendly_fire"),
                        result.getInt("neutral_kills"),
                        result.getInt("rival_kills"),
                        result.getInt("civilian_kills"),
                        result.getInt("ally_kills"),
                        result.getInt("deaths"),
                        result.getLong("last_seen"),
                        nullToEmpty(result.getString("packed_past_clans")),
                        nullToEmpty(result.getString("resign_times")),
                        nullToEmpty(result.getString("flags")),
                        nullToEmpty(result.getString("locale")),
                        false,
                        false,
                        result.getLong("state_version")));
            }
        }
    }

    private List<ClanMemberSnapshot> loadRoster(Connection connection, String tag, boolean forUpdate) throws SQLException {
        if (tag.isEmpty()) {
            return Collections.emptyList();
        }
        String sql = "SELECT uuid, name, leader, trusted, join_date, flags FROM `" + playersTable()
                + "` WHERE LOWER(tag) = LOWER(?)" + forUpdateSuffix(forUpdate);
        List<ClanMemberSnapshot> members = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, tag);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    String uuidValue = result.getString("uuid");
                    if (uuidValue == null || uuidValue.isEmpty()) {
                        continue;
                    }
                    members.add(new ClanMemberSnapshot(
                            UUID.fromString(uuidValue),
                            nullToEmpty(result.getString("name")),
                            result.getBoolean("leader"),
                            result.getBoolean("trusted"),
                            extractRankId(result.getString("flags")),
                            result.getLong("join_date"),
                            tag));
                }
            }
        }
        return members;
    }

    private long lockClanRow(Connection connection, long clanId) throws SQLException {
        String sql = "SELECT state_version FROM `" + clansTable() + "` WHERE id = ?" + forUpdateSuffix(true);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, clanId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getLong("state_version") : -1L;
            }
        }
    }

    private long lockPlayerRow(Connection connection, UUID uuid) throws SQLException {
        String sql = "SELECT state_version FROM `" + playersTable() + "` WHERE uuid = ?" + forUpdateSuffix(true);
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getLong("state_version") : -1L;
            }
        }
    }

    private void insertClanRow(Connection connection, ClanStateSnapshot snapshot, long stateVersion) throws SQLException {
        String sql = "INSERT INTO `" + clansTable() + "` (id, verified, tag, color_tag, name, description, friendly_fire, "
                + "founded, last_used, packed_allies, packed_rivals, packed_bb, cape_url, flags, balance, fee_enabled, "
                + "fee_value, ranks, banner, state_version) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bindClanSnapshot(statement, snapshot, stateVersion);
            statement.executeUpdate();
        }
    }

    private void updateClanRow(
            Connection connection,
            ClanStateSnapshot snapshot,
            long newVersion,
            long expectedVersion) throws SQLException {
        String sql = "UPDATE `" + clansTable() + "` SET verified = ?, tag = ?, color_tag = ?, name = ?, description = ?, "
                + "friendly_fire = ?, founded = ?, last_used = ?, packed_allies = ?, packed_rivals = ?, packed_bb = ?, "
                + "flags = ?, fee_enabled = ?, fee_value = ?, ranks = ?, banner = ?, "
                + "state_version = ? WHERE id = ? AND state_version = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = 1;
            statement.setInt(index++, snapshot.isVerified() ? 1 : 0);
            statement.setString(index++, snapshot.getTag());
            statement.setString(index++, snapshot.getColorTag());
            statement.setString(index++, snapshot.getName());
            statement.setString(index++, snapshot.getDescription());
            statement.setInt(index++, snapshot.isFriendlyFire() ? 1 : 0);
            statement.setLong(index++, snapshot.getFounded());
            statement.setLong(index++, snapshot.getLastUsed());
            statement.setString(index++, snapshot.getPackedAllies());
            statement.setString(index++, snapshot.getPackedRivals());
            statement.setString(index++, snapshot.getPackedBb());
            statement.setString(index++, snapshot.getFlags());
            statement.setInt(index++, snapshot.isFeeEnabled() ? 1 : 0);
            statement.setDouble(index++, snapshot.getFeeValue());
            statement.setString(index++, snapshot.getRanksJson());
            statement.setString(index++, snapshot.getBannerYaml());
            statement.setLong(index++, newVersion);
            statement.setLong(index++, snapshot.getClanId());
            statement.setLong(index, expectedVersion);
            if (statement.executeUpdate() == 0) {
                throw new SQLException("Clan version conflict for id " + snapshot.getClanId());
            }
        }
    }

    private void bindClanSnapshot(PreparedStatement statement, ClanStateSnapshot snapshot, long stateVersion) throws SQLException {
        int index = 1;
        statement.setLong(index++, snapshot.getClanId());
        statement.setInt(index++, snapshot.isVerified() ? 1 : 0);
        statement.setString(index++, snapshot.getTag());
        statement.setString(index++, snapshot.getColorTag());
        statement.setString(index++, snapshot.getName());
        statement.setString(index++, snapshot.getDescription());
        statement.setInt(index++, snapshot.isFriendlyFire() ? 1 : 0);
        statement.setLong(index++, snapshot.getFounded());
        statement.setLong(index++, snapshot.getLastUsed());
        statement.setString(index++, snapshot.getPackedAllies());
        statement.setString(index++, snapshot.getPackedRivals());
        statement.setString(index++, snapshot.getPackedBb());
        statement.setString(index++, "");
        statement.setString(index++, snapshot.getFlags());
        statement.setDouble(index++, 0.0D);
        statement.setInt(index++, snapshot.isFeeEnabled() ? 1 : 0);
        statement.setDouble(index++, snapshot.getFeeValue());
        statement.setString(index++, snapshot.getRanksJson());
        statement.setString(index++, snapshot.getBannerYaml());
        statement.setLong(index, stateVersion);
    }

    private void deleteClanRow(Connection connection, long clanId, long expectedVersion) throws SQLException {
        String sql = "DELETE FROM `" + clansTable() + "` WHERE id = ? AND state_version = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, clanId);
            statement.setLong(2, expectedVersion);
            if (statement.executeUpdate() == 0) {
                throw new SQLException("Clan delete conflict for id " + clanId);
            }
        }
    }

    private void insertPlayerRow(Connection connection, PlayerStateSnapshot snapshot, long stateVersion) throws SQLException {
        String sql = "INSERT INTO `" + playersTable() + "` (uuid, name, leader, tag, friendly_fire, neutral_kills, "
                + "ally_kills, rival_kills, civilian_kills, deaths, last_seen, join_date, packed_past_clans, trusted, "
                + "flags, locale, resign_times, state_version) VALUES (?,?,0,'',?,?,?,?,?,?,?,0,?,0,?,?,?,?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = 1;
            statement.setString(index++, snapshot.getUuid().toString());
            statement.setString(index++, snapshot.getName());
            statement.setInt(index++, snapshot.isFriendlyFire() ? 1 : 0);
            statement.setInt(index++, snapshot.getNeutralKills());
            statement.setInt(index++, snapshot.getAllyKills());
            statement.setInt(index++, snapshot.getRivalKills());
            statement.setInt(index++, snapshot.getCivilianKills());
            statement.setInt(index++, snapshot.getDeaths());
            statement.setLong(index++, snapshot.getLastSeen());
            statement.setString(index++, snapshot.getPackedPastClans());
            statement.setString(index++, snapshot.getFlags());
            statement.setString(index++, snapshot.getLocale());
            statement.setString(index++, snapshot.getResignTimesJson());
            statement.setLong(index, stateVersion);
            statement.executeUpdate();
        }
    }

    private void updatePlayerRow(
            Connection connection,
            PlayerStateSnapshot snapshot,
            long newVersion,
            long expectedVersion) throws SQLException {
        String sql = "UPDATE `" + playersTable() + "` SET name = ?, friendly_fire = ?, neutral_kills = ?, ally_kills = ?, "
                + "rival_kills = ?, civilian_kills = ?, deaths = ?, last_seen = ?, packed_past_clans = ?, flags = ?, "
                + "locale = ?, resign_times = ?, state_version = ? WHERE uuid = ? AND state_version = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            int index = bindPlayerProfileValues(statement, 1, snapshot);
            statement.setLong(index++, newVersion);
            statement.setString(index++, snapshot.getUuid().toString());
            statement.setLong(index, expectedVersion);
            if (statement.executeUpdate() == 0) {
                throw new SQLException("Player version conflict for uuid " + snapshot.getUuid());
            }
        }
    }

    private int bindPlayerProfileValues(PreparedStatement statement, int index, PlayerStateSnapshot snapshot) throws SQLException {
        statement.setString(index++, snapshot.getName());
        statement.setInt(index++, snapshot.isFriendlyFire() ? 1 : 0);
        statement.setInt(index++, snapshot.getNeutralKills());
        statement.setInt(index++, snapshot.getAllyKills());
        statement.setInt(index++, snapshot.getRivalKills());
        statement.setInt(index++, snapshot.getCivilianKills());
        statement.setInt(index++, snapshot.getDeaths());
        statement.setLong(index++, snapshot.getLastSeen());
        statement.setString(index++, snapshot.getPackedPastClans());
        statement.setString(index++, snapshot.getFlags());
        statement.setString(index++, snapshot.getLocale());
        statement.setString(index++, snapshot.getResignTimesJson());
        return index;
    }

    private void deletePlayerRow(Connection connection, UUID uuid, long expectedVersion) throws SQLException {
        String sql = "DELETE FROM `" + playersTable() + "` WHERE uuid = ? AND state_version = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());
            statement.setLong(2, expectedVersion);
            if (statement.executeUpdate() == 0) {
                throw new SQLException("Player delete conflict for uuid " + uuid);
            }
        }
    }

    private void syncRoster(Connection connection, ClanStateSnapshot snapshot) throws SQLException {
        Set<UUID> memberIds = new HashSet<>();
        for (ClanMemberSnapshot member : snapshot.getRoster()) {
            memberIds.add(member.getPlayerUuid());
            upsertMember(connection, member);
        }
        clearRemovedMembers(connection, snapshot.getTag(), memberIds);
    }

    private void upsertMember(Connection connection, ClanMemberSnapshot member) throws SQLException {
        String flags = mergeRankIntoFlags(readPlayerFlags(connection, member.getPlayerUuid()), member.getRankId());
        String updateSql = "UPDATE `" + playersTable() + "` SET name = ?, leader = ?, tag = ?, trusted = ?, join_date = ?, flags = ? "
                + "WHERE uuid = ?";
        try (PreparedStatement statement = connection.prepareStatement(updateSql)) {
            statement.setString(1, member.getName());
            statement.setInt(2, member.isLeader() ? 1 : 0);
            statement.setString(3, member.getClanTag());
            statement.setInt(4, member.isTrusted() ? 1 : 0);
            statement.setLong(5, member.getJoinDate());
            statement.setString(6, flags);
            statement.setString(7, member.getPlayerUuid().toString());
            if (statement.executeUpdate() > 0) {
                return;
            }
        }
        String insertSql = "INSERT INTO `" + playersTable() + "` (uuid, name, leader, tag, friendly_fire, neutral_kills, "
                + "ally_kills, rival_kills, civilian_kills, deaths, last_seen, join_date, packed_past_clans, trusted, "
                + "flags, locale, resign_times, state_version) VALUES (?,?,?,?,0,0,0,0,0,0,?,?,'',?,?,?,'{}',0)";
        try (PreparedStatement statement = connection.prepareStatement(insertSql)) {
            statement.setString(1, member.getPlayerUuid().toString());
            statement.setString(2, member.getName());
            statement.setInt(3, member.isLeader() ? 1 : 0);
            statement.setString(4, member.getClanTag());
            statement.setLong(5, System.currentTimeMillis());
            statement.setLong(6, member.getJoinDate());
            statement.setInt(7, member.isTrusted() ? 1 : 0);
            statement.setString(8, flags);
            statement.setString(9, "en");
            statement.executeUpdate();
        }
    }

    private void clearRemovedMembers(Connection connection, String tag, Set<UUID> retainedMemberIds) throws SQLException {
        List<UUID> existing = new ArrayList<>();
        String selectSql = "SELECT uuid FROM `" + playersTable() + "` WHERE LOWER(tag) = LOWER(?)";
        try (PreparedStatement statement = connection.prepareStatement(selectSql)) {
            statement.setString(1, tag);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    String uuidValue = result.getString("uuid");
                    if (uuidValue != null && !uuidValue.isEmpty()) {
                        existing.add(UUID.fromString(uuidValue));
                    }
                }
            }
        }
        String clearSql = "UPDATE `" + playersTable() + "` SET tag = '', leader = 0, trusted = 0 WHERE uuid = ?";
        for (UUID uuid : existing) {
            if (!retainedMemberIds.contains(uuid)) {
                try (PreparedStatement statement = connection.prepareStatement(clearSql)) {
                    statement.setString(1, uuid.toString());
                    statement.executeUpdate();
                }
            }
        }
    }

    private void clearRosterForTag(Connection connection, String tag) throws SQLException {
        String sql = "UPDATE `" + playersTable() + "` SET tag = '', leader = 0, trusted = 0 WHERE LOWER(tag) = LOWER(?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, tag);
            statement.executeUpdate();
        }
    }

    private String requireClanTag(Connection connection, long clanId) throws SQLException {
        String sql = "SELECT tag FROM `" + clansTable() + "` WHERE id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, clanId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException("Missing clan tag for id " + clanId);
                }
                return nullToEmpty(result.getString("tag"));
            }
        }
    }

    private String readPlayerFlags(Connection connection, UUID uuid) throws SQLException {
        String sql = "SELECT flags FROM `" + playersTable() + "` WHERE uuid = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? nullToEmpty(result.getString("flags")) : "{}";
            }
        }
    }

    private UUID insertOutbox(
            Connection connection,
            StateAggregate aggregate,
            long stateVersion,
            StateEventType eventType,
            String payload) throws SQLException {
        UUID eventId = UUID.randomUUID();
        long createdAt = System.currentTimeMillis();
        String sql = "INSERT INTO `" + outboxTable() + "` (event_id, group_id, aggregate_type, aggregate_id, state_version, "
                + "event_type, schema_version, payload, created_at, published_at, stream_id, attempts, last_error) "
                + "VALUES (?,?,?,?,?,?,?,?,?,NULL,NULL,0,NULL)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, eventId.toString());
            statement.setString(2, groupId);
            statement.setString(3, aggregate.getType().name());
            statement.setString(4, aggregate.getId());
            statement.setLong(5, stateVersion);
            statement.setString(6, eventType.name());
            statement.setInt(7, StateEvent.SCHEMA_VERSION);
            statement.setString(8, payload);
            statement.setLong(9, createdAt);
            statement.executeUpdate();
        }
        return eventId;
    }

    private OutboxRecord readOutboxRecord(ResultSet result) throws SQLException {
        Long publishedAt = result.getObject("published_at") == null ? null : result.getLong("published_at");
        return new OutboxRecord(
                UUID.fromString(result.getString("event_id")),
                result.getString("group_id"),
                StateAggregateType.valueOf(result.getString("aggregate_type")),
                result.getString("aggregate_id"),
                result.getLong("state_version"),
                StateEventType.valueOf(result.getString("event_type")),
                result.getInt("schema_version"),
                result.getString("payload"),
                result.getLong("created_at"),
                publishedAt,
                result.getString("stream_id"),
                result.getInt("attempts"),
                result.getString("last_error"));
    }

    private String forUpdateSuffix(boolean forUpdate) {
        return mysql && forUpdate ? " FOR UPDATE" : "";
    }

    private String clansTable() {
        return tablePrefix + "clans";
    }

    private String playersTable() {
        return tablePrefix + "players";
    }

    private String outboxTable() {
        return tablePrefix + "state_outbox";
    }

    private static String nullToEmpty(@Nullable String value) {
        return value == null ? "" : value;
    }

    private static String extractRankId(@Nullable String flagsJson) {
        if (flagsJson == null || flagsJson.trim().isEmpty()) {
            return "";
        }
        try {
            JsonObject object = new JsonParser().parse(flagsJson).getAsJsonObject();
            return object.has("rank") ? nullToEmpty(object.get("rank").getAsString()) : "";
        } catch (RuntimeException ex) {
            return "";
        }
    }

    private static String mergeRankIntoFlags(String flagsJson, String rankId) {
        JsonObject object;
        try {
            object = flagsJson == null || flagsJson.trim().isEmpty()
                    ? new JsonObject()
                    : new JsonParser().parse(flagsJson).getAsJsonObject();
        } catch (RuntimeException ex) {
            object = new JsonObject();
        }
        object.addProperty("rank", rankId == null ? "" : rankId);
        return object.toString();
    }

    private static <T> T requireSnapshot(Optional<T> snapshot) {
        return snapshot.orElseThrow(() -> new IllegalStateException("Committed snapshot missing"));
    }
}

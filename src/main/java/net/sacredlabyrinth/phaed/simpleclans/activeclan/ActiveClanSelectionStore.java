package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

/**
 * Persists each player's active clan choice on the events runtime in a dedicated SQLite
 * database ({@code active-clans.db}), independent of {@code StorageManager}. All JDBC access
 * happens on a single-thread executor so the underlying {@link Connection} is never touched
 * concurrently; callers only see {@link CompletionStage} results.
 */
public final class ActiveClanSelectionStore implements AutoCloseable {

    private static final String TABLE = "sc_active_clan_selection";

    private final ExecutorService executor;
    private final Connection connection;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    public ActiveClanSelectionStore(@NotNull File dataFolder) {
        this(buildJdbcUrl(new File(dataFolder, "active-clans.db")), createExecutor());
    }

    ActiveClanSelectionStore(@NotNull String jdbcUrl, @NotNull ExecutorService executor) {
        this.executor = executor;
        try {
            this.connection = executor.submit(() -> openConnection(jdbcUrl)).get();
        } catch (Exception ex) {
            executor.shutdownNow();
            throw new IllegalStateException("Failed to open active clan selection store at " + jdbcUrl, unwrap(ex));
        }
    }

    /**
     * Looks up the persisted active clan selection for {@code playerUuid}, if any.
     */
    public CompletionStage<Optional<ActiveClanSelection>> find(@NotNull UUID playerUuid) {
        return supplyAsync(() -> doFind(playerUuid));
    }

    /**
     * Inserts or replaces the persisted active clan selection for {@code selection}'s player.
     */
    public CompletionStage<Void> save(@NotNull ActiveClanSelection selection) {
        return supplyAsync(() -> {
            doSave(selection);
            return null;
        });
    }

    /**
     * Removes the persisted active clan selection for {@code playerUuid}, if any.
     */
    public CompletionStage<Void> delete(@NotNull UUID playerUuid) {
        return supplyAsync(() -> {
            doDelete(playerUuid);
            return null;
        });
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            try {
                executor.submit(this::closeConnectionQuietly).get(5, TimeUnit.SECONDS);
            } catch (Exception ignored) {
                // best effort; the executor is shut down regardless below
            } finally {
                executor.shutdownNow();
            }
        }
    }

    private Optional<ActiveClanSelection> doFind(UUID playerUuid) {
        String sql = "SELECT group_id, clan_id, clan_tag_snapshot, clan_name_snapshot, selected_at"
                + " FROM " + TABLE + " WHERE player_uuid = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, playerUuid.toString());
            try (ResultSet resultSet = statement.executeQuery()) {
                if (!resultSet.next()) {
                    return Optional.empty();
                }
                LeagueClanRef ref = new LeagueClanRef(
                        resultSet.getString("group_id"),
                        resultSet.getLong("clan_id"),
                        resultSet.getString("clan_tag_snapshot"),
                        resultSet.getString("clan_name_snapshot"));
                return Optional.of(new ActiveClanSelection(playerUuid, ref, resultSet.getLong("selected_at")));
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to find active clan selection for " + playerUuid, ex);
        }
    }

    private void doSave(ActiveClanSelection selection) {
        String sql = "INSERT INTO " + TABLE
                + " (player_uuid, group_id, clan_id, clan_tag_snapshot, clan_name_snapshot, selected_at)"
                + " VALUES (?, ?, ?, ?, ?, ?)"
                + " ON CONFLICT(player_uuid) DO UPDATE SET"
                + " group_id = excluded.group_id,"
                + " clan_id = excluded.clan_id,"
                + " clan_tag_snapshot = excluded.clan_tag_snapshot,"
                + " clan_name_snapshot = excluded.clan_name_snapshot,"
                + " selected_at = excluded.selected_at";
        runInTransaction(() -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                LeagueClanRef ref = selection.getClanRef();
                statement.setString(1, selection.getPlayerUuid().toString());
                statement.setString(2, ref.getGroupId());
                statement.setLong(3, ref.getClanId());
                statement.setString(4, ref.getClanTagSnapshot());
                statement.setString(5, ref.getClanNameSnapshot());
                statement.setLong(6, selection.getSelectedAt());
                statement.executeUpdate();
            }
        }, "Failed to save active clan selection for " + selection.getPlayerUuid());
    }

    private void doDelete(UUID playerUuid) {
        String sql = "DELETE FROM " + TABLE + " WHERE player_uuid = ?";
        runInTransaction(() -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setString(1, playerUuid.toString());
                statement.executeUpdate();
            }
        }, "Failed to delete active clan selection for " + playerUuid);
    }

    private void runInTransaction(SqlAction action, String failureMessage) {
        boolean previousAutoCommit = true;
        try {
            previousAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            action.run();
            connection.commit();
        } catch (SQLException ex) {
            rollbackQuietly();
            throw new IllegalStateException(failureMessage, ex);
        } finally {
            restoreAutoCommitQuietly(previousAutoCommit);
        }
    }

    private void rollbackQuietly() {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // connection may already be unusable; nothing more we can do here
        }
    }

    private void restoreAutoCommitQuietly(boolean autoCommit) {
        try {
            connection.setAutoCommit(autoCommit);
        } catch (SQLException ignored) {
            // connection may already be unusable; nothing more we can do here
        }
    }

    private Void closeConnectionQuietly() {
        try {
            if (!connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException ignored) {
            // best effort close
        }
        return null;
    }

    private <T> CompletionStage<T> supplyAsync(Supplier<T> supplier) {
        if (closed.get()) {
            return failedStage(new IllegalStateException("ActiveClanSelectionStore is closed"));
        }
        CompletableFuture<T> future = new CompletableFuture<>();
        try {
            executor.execute(() -> {
                try {
                    future.complete(supplier.get());
                } catch (Throwable ex) {
                    future.completeExceptionally(ex);
                }
            });
        } catch (RejectedExecutionException ex) {
            future.completeExceptionally(new IllegalStateException("ActiveClanSelectionStore is closed", ex));
        }
        return future;
    }

    private static <T> CompletableFuture<T> failedStage(Throwable ex) {
        CompletableFuture<T> future = new CompletableFuture<>();
        future.completeExceptionally(ex);
        return future;
    }

    private static Connection openConnection(String jdbcUrl) throws SQLException {
        Connection connection = DriverManager.getConnection(jdbcUrl);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA busy_timeout = 5000;");
            statement.execute("CREATE TABLE IF NOT EXISTS " + TABLE + " ("
                    + "player_uuid TEXT PRIMARY KEY NOT NULL,"
                    + "group_id TEXT NOT NULL,"
                    + "clan_id INTEGER NOT NULL,"
                    + "clan_tag_snapshot TEXT NOT NULL,"
                    + "clan_name_snapshot TEXT NOT NULL,"
                    + "selected_at INTEGER NOT NULL)");
        }
        return connection;
    }

    private static String buildJdbcUrl(File dbFile) {
        File parent = dbFile.getParentFile();
        if (parent != null && !parent.isDirectory() && !parent.mkdirs() && !parent.isDirectory()) {
            throw new IllegalStateException("Failed to create data folder: " + parent);
        }
        return "jdbc:sqlite:" + dbFile.getAbsolutePath();
    }

    private static ExecutorService createExecutor() {
        return Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "SimpleClans-ActiveClanSelectionStore");
            thread.setDaemon(true);
            return thread;
        });
    }

    private static Throwable unwrap(Throwable throwable) {
        Throwable cause = throwable.getCause();
        return cause != null ? cause : throwable;
    }

    @FunctionalInterface
    private interface SqlAction {
        void run() throws SQLException;
    }
}

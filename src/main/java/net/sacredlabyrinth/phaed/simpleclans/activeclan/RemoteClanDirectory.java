package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueGroupRegistry;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.JdbcClanStateRepository;
import org.jetbrains.annotations.NotNull;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Discovers and revalidates clan memberships against one or more remote MySQL sources
 * (one per league group). Discovery is all-or-nothing: any source failure fails the whole
 * {@link #findMemberships(UUID)} call. Revalidation via {@link #findMembership(UUID, LeagueClanRef)}
 * only queries the source the caller already selected.
 */
public final class RemoteClanDirectory implements AutoCloseable, RemoteClanSnapshotSource {

    /**
     * Upper bound on discovery worker threads regardless of how many sources are configured.
     */
    private static final int MAX_DISCOVERY_THREADS = 8;

    private final Map<String, HikariDataSource> pools;
    private final Map<String, String> tablePrefixes;
    private final Map<String, String> groupDisplayNames;
    private final ExecutorService executor;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    public RemoteClanDirectory(@NotNull LeagueGroupRegistry groupRegistry,
                                @NotNull Map<String, RemoteClanSourceConfig> sources) {
        this(groupRegistry, sources, createExecutor(sources.size()));
    }

    RemoteClanDirectory(@NotNull LeagueGroupRegistry groupRegistry,
                         @NotNull Map<String, RemoteClanSourceConfig> sources,
                         @NotNull ExecutorService executor) {
        this.executor = executor;
        Map<String, HikariDataSource> createdPools = new LinkedHashMap<>();
        Map<String, String> prefixes = new LinkedHashMap<>();
        Map<String, String> displayNames = new LinkedHashMap<>();
        try {
            for (Map.Entry<String, RemoteClanSourceConfig> entry : sources.entrySet()) {
                String groupId = entry.getKey();
                RemoteClanSourceConfig config = entry.getValue();
                String displayName = groupRegistry.findDisplayName(groupId)
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Unknown league group for clan source: " + groupId));
                displayNames.put(groupId, displayName);
                prefixes.put(groupId, config.getTablePrefix());
                createdPools.put(groupId, createPool(config));
            }
        } catch (RuntimeException ex) {
            createdPools.values().forEach(RemoteClanDirectory::closeQuietly);
            throw ex;
        }
        this.pools = Collections.unmodifiableMap(createdPools);
        this.tablePrefixes = Collections.unmodifiableMap(prefixes);
        this.groupDisplayNames = Collections.unmodifiableMap(displayNames);
    }

    /**
     * Discovers every clan membership for {@code playerUuid} across all configured sources.
     * Fails the whole stage exceptionally with {@link RemoteClanDirectoryException} if any
     * single source cannot be queried; never returns a partial result.
     */
    public CompletionStage<List<LeagueClanRef>> findMemberships(@NotNull UUID playerUuid) {
        if (closed.get()) {
            return failedFuture(new RemoteClanDirectoryException("RemoteClanDirectory is closed"));
        }
        if (pools.isEmpty()) {
            return CompletableFuture.completedFuture(Collections.emptyList());
        }
        List<CompletableFuture<List<LeagueClanRef>>> futures = new ArrayList<>();
        for (Map.Entry<String, HikariDataSource> entry : pools.entrySet()) {
            String groupId = entry.getKey();
            futures.add(CompletableFuture.supplyAsync(
                    () -> queryMemberships(groupId, entry.getValue(), tablePrefixes.get(groupId), playerUuid),
                    executor));
        }

        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                .thenApply(ignored -> {
                    List<LeagueClanRef> combined = new ArrayList<>();
                    for (CompletableFuture<List<LeagueClanRef>> future : futures) {
                        combined.addAll(future.join());
                    }
                    combined.sort(Comparator
                            .comparing((LeagueClanRef ref) -> groupDisplayNames.getOrDefault(ref.getGroupId(), ref.getGroupId()))
                            .thenComparing(LeagueClanRef::getClanTagSnapshot)
                            .thenComparingLong(LeagueClanRef::getClanId));
                    return List.copyOf(combined);
                })
                .exceptionally(RemoteClanDirectory::rethrowAsDirectoryException);
    }

    /**
     * Revalidates that {@code playerUuid} still holds {@code selected} by querying only
     * {@code selected.getGroupId()}. Returns {@link Optional#empty()} exclusively when the
     * source confirms the player no longer holds that exact clan id; any unavailability of the
     * source completes the stage exceptionally instead.
     */
    public CompletionStage<Optional<LeagueClanRef>> findMembership(@NotNull UUID playerUuid,
                                                                     @NotNull LeagueClanRef selected) {
        if (closed.get()) {
            return failedFuture(new RemoteClanDirectoryException("RemoteClanDirectory is closed"));
        }
        HikariDataSource pool = pools.get(selected.getGroupId());
        if (pool == null) {
            return failedFuture(new RemoteClanDirectoryException(
                    "Unknown clan source group: " + selected.getGroupId()));
        }
        String prefix = tablePrefixes.get(selected.getGroupId());
        return CompletableFuture.supplyAsync(() -> {
                    List<LeagueClanRef> memberships = queryMemberships(
                            selected.getGroupId(), pool, prefix, playerUuid);
                    return memberships.stream()
                            .filter(ref -> ref.getClanId() == selected.getClanId())
                            .findFirst();
                }, executor)
                .exceptionally(RemoteClanDirectory::rethrowAsDirectoryException);
    }

    @Override
    public CompletionStage<ClanStateSnapshot> loadClanSnapshot(@NotNull String groupId, long clanId) {
        if (closed.get()) {
            return failedFuture(new RemoteClanDirectoryException("RemoteClanDirectory is closed"));
        }
        HikariDataSource pool = pools.get(groupId);
        if (pool == null) {
            return failedFuture(new RemoteClanDirectoryException("Unknown clan source group: " + groupId));
        }
        String prefix = tablePrefixes.get(groupId);
        return CompletableFuture.supplyAsync(() -> {
            JdbcClanStateRepository repository = new JdbcClanStateRepository(
                    () -> {
                        try {
                            return pool.getConnection();
                        } catch (SQLException ex) {
                            throw new RemoteClanDirectoryException("Failed to open clan source connection", ex);
                        }
                    },
                    prefix,
                    groupId,
                    true);
            try {
                return repository.loadClan(clanId).orElse(null);
            } catch (SQLException ex) {
                throw new RemoteClanDirectoryException("Failed to load clan snapshot for group " + groupId, ex);
            }
        }, executor).exceptionally(RemoteClanDirectory::rethrowAsDirectoryException);
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            pools.values().forEach(RemoteClanDirectory::closeQuietly);
            executor.shutdownNow();
        }
    }

    private static <T> T rethrowAsDirectoryException(Throwable throwable) {
        Throwable cause = unwrap(throwable);
        if (cause instanceof RemoteClanDirectoryException) {
            throw (RemoteClanDirectoryException) cause;
        }
        throw new RemoteClanDirectoryException("Failed to query remote clan directory", cause);
    }

    private static Throwable unwrap(Throwable throwable) {
        Throwable current = throwable;
        while ((current instanceof CompletionException || current instanceof ExecutionException)
                && current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }

    private static <T> CompletableFuture<T> failedFuture(Throwable ex) {
        CompletableFuture<T> future = new CompletableFuture<>();
        future.completeExceptionally(ex);
        return future;
    }

    private static ExecutorService createExecutor(int sourceCount) {
        int size = Math.max(1, Math.min(sourceCount, MAX_DISCOVERY_THREADS));
        return Executors.newFixedThreadPool(size);
    }

    private static List<LeagueClanRef> queryMemberships(@NotNull String groupId,
                                                          @NotNull HikariDataSource pool,
                                                          @NotNull String tablePrefix,
                                                          @NotNull UUID playerUuid) {
        String playersTable = validatedTable(tablePrefix, "players");
        String clansTable = validatedTable(tablePrefix, "clans");
        String sql = "SELECT c.id, c.tag, c.name FROM `" + playersTable + "` p"
                + " JOIN `" + clansTable + "` c ON c.tag = p.tag"
                + " WHERE p.uuid = ?";
        try (Connection connection = pool.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, playerUuid.toString());
            try (ResultSet resultSet = statement.executeQuery()) {
                List<LeagueClanRef> refs = new ArrayList<>();
                while (resultSet.next()) {
                    refs.add(new LeagueClanRef(
                            groupId,
                            resultSet.getLong("id"),
                            resultSet.getString("tag"),
                            resultSet.getString("name")));
                }
                return refs;
            }
        } catch (SQLException ex) {
            throw new RemoteClanDirectoryException("Failed to query clan source for group " + groupId, ex);
        }
    }

    private static String validatedTable(@NotNull String tablePrefix, @NotNull String logicalName) {
        if (!tablePrefix.matches("[A-Za-z0-9_]+")) {
            throw new RemoteClanDirectoryException("Invalid table prefix: " + tablePrefix);
        }
        return tablePrefix + logicalName;
    }

    private static HikariDataSource createPool(@NotNull RemoteClanSourceConfig config) {
        HikariConfig hikariConfig = new HikariConfig();
        if (config.getDatabase().startsWith("jdbc:")) {
            hikariConfig.setJdbcUrl(config.getDatabase());
        } else {
            hikariConfig.setJdbcUrl("jdbc:mysql://" + config.getHost() + ":" + config.getPort()
                    + "/" + config.getDatabase() + "?useSSL=false");
            hikariConfig.setUsername(config.getUsername());
            hikariConfig.setPassword(config.getPassword());
        }
        hikariConfig.setMaximumPoolSize(2);
        hikariConfig.setMinimumIdle(0);
        hikariConfig.setConnectionTimeout(5000);
        hikariConfig.setValidationTimeout(3000);
        hikariConfig.setPoolName("sc-clan-source-" + config.getGroupId());
        return new HikariDataSource(hikariConfig);
    }

    private static void closeQuietly(HikariDataSource dataSource) {
        if (dataSource != null) {
            dataSource.close();
        }
    }
}

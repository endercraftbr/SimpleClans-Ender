package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.BukkitClanStateProjection;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateProjection;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateRepository;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateService;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.DefaultClanStateService;
import net.sacredlabyrinth.phaed.simpleclans.state.LocalClanStateCoordinator;
import net.sacredlabyrinth.phaed.simpleclans.state.PlayerStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.RedisClanStateCoordinator;
import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregateType;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEventType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Composes repository, transport, barrier, outbox, consumer, projection and service for the {@code full} runtime.
 */
public final class ClanStateRuntime implements AutoCloseable {

    public enum BootstrapPhase {
        STOPPED,
        STARTING,
        BOOTSTRAPPING,
        ACTIVE,
        FAILED
    }

    private static final Logger LOGGER = Logger.getLogger("SimpleClans");

    private final String groupId;
    private final String serverId;
    private final String buildFingerprint;
    private final int schemaVersion;
    private final boolean distributed;
    private final ClanStateRepository repository;
    private final ClanStateTransport transport;
    private final ClanStateReadinessGate readinessGate;
    private final BukkitClanStateProjection projection;
    private final StateSyncBarrier barrier;
    private final StateOutboxDispatcher outboxDispatcher;
    private final StateEventConsumer eventConsumer;
    private final ClanStateService service;
    private final RepositoryOutboxSource outboxSource;
    private final Executor mainThreadExecutor;
    private final Executor jdbcExecutor;
    private final ScheduledExecutorService leaseRenewer;
    private final Duration leaseTtl;
    private final AtomicBoolean started = new AtomicBoolean();

    private volatile BootstrapPhase phase = BootstrapPhase.STOPPED;
    private volatile @Nullable String lastError;

    public ClanStateRuntime(
            @NotNull String groupId,
            @NotNull String serverId,
            @NotNull String buildFingerprint,
            int schemaVersion,
            boolean distributed,
            @NotNull ClanStateRepository repository,
            @NotNull ClanStateTransport transport,
            @NotNull BukkitClanStateProjection projection,
            @NotNull Executor mainThreadExecutor,
            @NotNull Executor jdbcExecutor,
            @NotNull Duration leaseTtl) {
        this.groupId = Objects.requireNonNull(groupId, "groupId").trim();
        this.serverId = Objects.requireNonNull(serverId, "serverId").trim();
        this.buildFingerprint = Objects.requireNonNull(buildFingerprint, "buildFingerprint");
        this.schemaVersion = schemaVersion;
        this.distributed = distributed;
        this.repository = Objects.requireNonNull(repository, "repository");
        this.transport = Objects.requireNonNull(transport, "transport");
        this.projection = Objects.requireNonNull(projection, "projection");
        this.mainThreadExecutor = Objects.requireNonNull(mainThreadExecutor, "mainThreadExecutor");
        this.jdbcExecutor = Objects.requireNonNull(jdbcExecutor, "jdbcExecutor");
        this.leaseTtl = Objects.requireNonNull(leaseTtl, "leaseTtl");
        this.readinessGate = new ClanStateReadinessGate();
        this.barrier = new StateSyncBarrier(transport, groupId);
        this.outboxSource = new RepositoryOutboxSource(repository);
        this.outboxDispatcher = new StateOutboxDispatcher(outboxSource, transport, 32, 1_000L);
        this.eventConsumer = new StateEventConsumer(
                groupId,
                serverId,
                transport,
                readinessGate,
                this::applyTransportEvent,
                mainThreadExecutor,
                this::reloadAggregateVersion);
        this.service = new DefaultClanStateService(
                repository,
                distributed
                        ? new RedisClanStateCoordinator(
                                repository, projection, barrier, groupId, leaseTtl, jdbcExecutor, mainThreadExecutor)
                        : new LocalClanStateCoordinator(
                                repository, projection, jdbcExecutor, mainThreadExecutor),
                jdbcExecutor);
        this.leaseRenewer = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "clan-state-lease-" + serverId);
            thread.setDaemon(true);
            return thread;
        });
    }

    public void start() {
        if (!started.compareAndSet(false, true)) {
            return;
        }
        phase = BootstrapPhase.STARTING;
        try {
            validateConfiguration();
            phase = BootstrapPhase.BOOTSTRAPPING;
            bootstrapFromSql();
            eventConsumer.start();
            if (distributed) {
                validatePeerCompatibility();
                publishActiveLease();
                scheduleLeaseRenewal();
            }
            outboxDispatcher.start();
            phase = BootstrapPhase.ACTIVE;
            LOGGER.info("Clan state runtime ACTIVE for group=" + groupId + " server=" + serverId);
        } catch (Exception ex) {
            phase = BootstrapPhase.FAILED;
            lastError = ex.getClass().getSimpleName()
                    + (ex.getMessage() == null ? "" : ": " + ex.getMessage());
            LOGGER.log(Level.SEVERE, "Clan state bootstrap failed", ex);
            throw new IllegalStateException("Clan state bootstrap failed: " + lastError, ex);
        }
    }

    public void stop() {
        if (!started.compareAndSet(true, false)) {
            return;
        }
        phase = BootstrapPhase.STOPPED;
        leaseRenewer.shutdownNow();
        outboxDispatcher.close();
        eventConsumer.close();
        barrier.close();
        if (distributed) {
            try {
                transport.removeLease(serverId).get(5, TimeUnit.SECONDS);
            } catch (Exception ignored) {
                // best effort
            }
        }
        transport.close();
    }

    @Override
    public void close() {
        stop();
    }

    public BootstrapPhase getPhase() {
        return phase;
    }

    public boolean isServingReads() {
        return phase == BootstrapPhase.ACTIVE;
    }

    public @Nullable String getLastError() {
        return lastError;
    }

    public ClanStateReadinessGate getReadinessGate() {
        return readinessGate;
    }

    public ClanStateService getService() {
        return service;
    }

    public ClanStateProjection getProjection() {
        return projection;
    }

    public ClanStateTransport getTransport() {
        return transport;
    }

    public RepositoryOutboxSource getOutboxSource() {
        return outboxSource;
    }

    public String getGroupId() {
        return groupId;
    }

    public String getServerId() {
        return serverId;
    }

    public String getBuildFingerprint() {
        return buildFingerprint;
    }

    public int getSchemaVersion() {
        return schemaVersion;
    }

    public boolean isDistributed() {
        return distributed;
    }

    public StateInstanceRole getRole() {
        return StateInstanceRole.FULL;
    }

    public ClanStateHealth snapshotHealth() {
        return ClanStateHealth.capture(this);
    }

    /**
     * Reloads the authoritative SQL snapshot and applies it to the local projection.
     * Used when a mutation committed but local convergence failed.
     */
    public boolean reconcileClanProjection(long clanId) {
        StateAggregate aggregate = StateAggregate.clan(clanId);
        try {
            long version = reloadAggregateVersion(aggregate).get(10, TimeUnit.SECONDS);
            readinessGate.markReady(aggregate, version);
            return true;
        } catch (Exception ex) {
            lastError = ex.getMessage();
            LOGGER.warning("Failed to reconcile clan projection for clanId=" + clanId + ": " + ex.getMessage());
            return false;
        }
    }

    public boolean reloadRecoveringAggregate(@NotNull StateAggregate aggregate) {
        Objects.requireNonNull(aggregate, "aggregate");
        if (readinessGate.status(aggregate) != ClanStateReadinessGate.ReadinessStatus.RECOVERING) {
            return false;
        }
        try {
            CompletableFuture<Long> future = new CompletableFuture<>();
            jdbcExecutor.execute(() -> {
                try {
                    long version = outboxSource.reloadAggregate(aggregate);
                    if (aggregate.getType() == StateAggregateType.CLAN) {
                        outboxSource.loadClan(aggregate.getClanId()).ifPresent(snapshot ->
                                mainThreadExecutor.execute(() -> projection.replace(snapshot)));
                    } else {
                        outboxSource.loadPlayer(aggregate.getPlayerUuid()).ifPresent(snapshot ->
                                mainThreadExecutor.execute(() -> projection.replace(snapshot)));
                    }
                    readinessGate.markReady(aggregate, version);
                    future.complete(version);
                } catch (Exception ex) {
                    future.completeExceptionally(ex);
                }
            });
            future.get(10, TimeUnit.SECONDS);
            return true;
        } catch (Exception ex) {
            lastError = ex.getMessage();
            return false;
        }
    }

    private void validateConfiguration() {
        if (groupId.isEmpty()) {
            throw new IllegalStateException("instance.group-id is required for clan state sync");
        }
        if (serverId.isEmpty()) {
            throw new IllegalStateException("instance.server-id is required for clan state sync");
        }
        if (buildFingerprint.isEmpty()) {
            throw new IllegalStateException("build fingerprint is required for clan state sync");
        }
    }

    private void bootstrapFromSql() throws Exception {
        List<ClanStateSnapshot> clans = jdbcExecutor instanceof ExecutorService
                ? CompletableFuture.supplyAsync(() -> safeLoadClans(), (ExecutorService) jdbcExecutor).get(30, TimeUnit.SECONDS)
                : safeLoadClans();
        List<PlayerStateSnapshot> players = jdbcExecutor instanceof ExecutorService
                ? CompletableFuture.supplyAsync(() -> safeLoadPlayers(), (ExecutorService) jdbcExecutor).get(30, TimeUnit.SECONDS)
                : safeLoadPlayers();

        CompletableFuture<Void> seed = new CompletableFuture<>();
        mainThreadExecutor.execute(() -> {
            try {
                for (ClanStateSnapshot snapshot : clans) {
                    projection.seedVersion(StateAggregate.clan(snapshot.getClanId()), snapshot.getStateVersion());
                    readinessGate.markReady(StateAggregate.clan(snapshot.getClanId()), snapshot.getStateVersion());
                }
                for (PlayerStateSnapshot snapshot : players) {
                    projection.seedVersion(StateAggregate.player(snapshot.getUuid()), snapshot.getStateVersion());
                    readinessGate.markReady(StateAggregate.player(snapshot.getUuid()), snapshot.getStateVersion());
                }
                seed.complete(null);
            } catch (Exception ex) {
                seed.completeExceptionally(ex);
            }
        });
        seed.get(30, TimeUnit.SECONDS);
    }

    private List<ClanStateSnapshot> safeLoadClans() {
        try {
            return outboxSource.loadAllClans();
        } catch (Exception ex) {
            throw new IllegalStateException("failed to load clan snapshots", ex);
        }
    }

    private List<PlayerStateSnapshot> safeLoadPlayers() {
        try {
            return outboxSource.loadAllPlayers();
        } catch (Exception ex) {
            throw new IllegalStateException("failed to load player snapshots", ex);
        }
    }

    private void validatePeerCompatibility() throws Exception {
        Set<InstanceLease> leases = transport.requiredInstances(StateAggregate.clan(1L)).get(10, TimeUnit.SECONDS);
        for (InstanceLease lease : leases) {
            if (!groupId.equals(lease.getGroupId())) {
                throw new IllegalStateException("incompatible peer group: " + lease.getGroupId());
            }
            if (lease.getSchemaVersion() != schemaVersion) {
                throw new IllegalStateException("incompatible schema on server " + lease.getServerId());
            }
            if (!buildFingerprint.equals(lease.getBuildFingerprint())) {
                throw new IllegalStateException("incompatible build on server " + lease.getServerId());
            }
            if (lease.getServerId().equals(serverId) && lease.getRole() == StateInstanceRole.FULL) {
                // duplicate live server-id for same role
                throw new IllegalStateException("duplicate live server-id: " + serverId);
            }
        }
    }

    private void publishActiveLease() throws Exception {
        InstanceLease lease = new InstanceLease(
                serverId,
                groupId,
                StateInstanceRole.FULL,
                buildFingerprint,
                schemaVersion,
                "ACTIVE",
                System.currentTimeMillis());
        transport.publishLease(lease).get(10, TimeUnit.SECONDS);
    }

    private void scheduleLeaseRenewal() {
        long renewMillis = Math.max(5_000L, leaseTtl.toMillis() / 3L);
        leaseRenewer.scheduleWithFixedDelay(() -> {
            try {
                if (phase != BootstrapPhase.ACTIVE) {
                    return;
                }
                InstanceLease lease = new InstanceLease(
                        serverId,
                        groupId,
                        StateInstanceRole.FULL,
                        buildFingerprint,
                        schemaVersion,
                        "ACTIVE",
                        System.currentTimeMillis());
                transport.publishLease(lease).get(5, TimeUnit.SECONDS);
            } catch (Exception ex) {
                lastError = ex.getMessage();
                LOGGER.log(Level.WARNING, "Failed to renew clan state lease", ex);
            }
        }, renewMillis, renewMillis, TimeUnit.MILLISECONDS);
    }

    private void applyTransportEvent(StateEvent event) throws Exception {
        StateAggregate aggregate = event.getAggregate();
        switch (event.getType()) {
            case SNAPSHOT:
                if (aggregate.getType() == StateAggregateType.CLAN) {
                    projection.replace(ClanStateSnapshot.fromJson(event.getPayloadJson()));
                } else {
                    projection.replace(PlayerStateSnapshot.fromJson(event.getPayloadJson()));
                }
                break;
            case DELETE:
                projection.delete(aggregate, event.getStateVersion());
                break;
            default:
                break;
        }
    }

    private CompletableFuture<Long> reloadAggregateVersion(StateAggregate aggregate) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                long version = outboxSource.reloadAggregate(aggregate);
                if (aggregate.getType() == StateAggregateType.CLAN) {
                    outboxSource.loadClan(aggregate.getClanId()).ifPresent(snapshot -> {
                        CompletableFuture<Void> applied = new CompletableFuture<>();
                        mainThreadExecutor.execute(() -> {
                            projection.replace(snapshot);
                            applied.complete(null);
                        });
                        applied.join();
                    });
                } else {
                    outboxSource.loadPlayer(aggregate.getPlayerUuid()).ifPresent(snapshot -> {
                        CompletableFuture<Void> applied = new CompletableFuture<>();
                        mainThreadExecutor.execute(() -> {
                            projection.replace(snapshot);
                            applied.complete(null);
                        });
                        applied.join();
                    });
                }
                return version;
            } catch (Exception ex) {
                throw new IllegalStateException(ex);
            }
        }, jdbcExecutor);
    }
}

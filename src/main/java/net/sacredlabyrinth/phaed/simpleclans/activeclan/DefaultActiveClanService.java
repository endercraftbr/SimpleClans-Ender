package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import net.sacredlabyrinth.phaed.simpleclans.activeclan.api.ActiveClanResult;
import net.sacredlabyrinth.phaed.simpleclans.activeclan.api.ActiveClanService;
import net.sacredlabyrinth.phaed.simpleclans.activeclan.api.ActiveClanStatus;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Resolves, persists, and materializes the player's active clan on the events runtime.
 *
 * <p>Concurrent {@link #ensureActiveClan} calls for the same UUID coalesce onto one pending
 * operation. Menu sessions keep that stage pending until {@link ActiveClanStatus#READY},
 * {@link ActiveClanStatus#NO_CLAN}, {@link ActiveClanStatus#DENIED},
 * {@link ActiveClanStatus#UNAVAILABLE}, or {@link ActiveClanStatus#CANCELLED}.
 */
public final class DefaultActiveClanService implements ActiveClanService {

    private final RemoteClanDirectory directory;
    private final ActiveClanSelectionStore store;
    private final ActiveClanMirrorRegistry mirrors;
    private final ActiveClanSelectionPresenter presenter;
    private final Executor mainThread;
    private final Set<String> selectionWorlds;
    private final Map<String, EventClanStateObserver> observers;

    private final ConcurrentHashMap<UUID, CompletableFuture<ActiveClanResult>> inFlight =
            new ConcurrentHashMap<>();
    private final ConcurrentHashMap<UUID, AtomicLong> generations = new ConcurrentHashMap<>();

    public DefaultActiveClanService(@NotNull RemoteClanDirectory directory,
                                    @NotNull ActiveClanSelectionStore store,
                                    @NotNull ActiveClanMirrorRegistry mirrors,
                                    @NotNull ActiveClanSelectionPresenter presenter,
                                    @NotNull Executor mainThread,
                                    @NotNull Set<String> selectionWorlds) {
        this(directory, store, mirrors, presenter, mainThread, selectionWorlds, Collections.emptyMap());
    }

    public DefaultActiveClanService(@NotNull RemoteClanDirectory directory,
                                    @NotNull ActiveClanSelectionStore store,
                                    @NotNull ActiveClanMirrorRegistry mirrors,
                                    @NotNull ActiveClanSelectionPresenter presenter,
                                    @NotNull Executor mainThread,
                                    @NotNull Set<String> selectionWorlds,
                                    @NotNull Map<String, EventClanStateObserver> observers) {
        this.directory = Objects.requireNonNull(directory, "directory");
        this.store = Objects.requireNonNull(store, "store");
        this.mirrors = Objects.requireNonNull(mirrors, "mirrors");
        this.presenter = Objects.requireNonNull(presenter, "presenter");
        this.mainThread = Objects.requireNonNull(mainThread, "mainThread");
        this.selectionWorlds = Collections.unmodifiableSet(
                Objects.requireNonNull(selectionWorlds, "selectionWorlds"));
        this.observers = Collections.unmodifiableMap(Objects.requireNonNull(observers, "observers"));
    }

    @Override
    public Optional<LeagueClanRef> getActiveClan(@NotNull UUID playerUuid) {
        return mirrors.findActiveClan(Objects.requireNonNull(playerUuid, "playerUuid"));
    }

    @Override
    public CompletionStage<ActiveClanResult> ensureActiveClan(@NotNull Player player) {
        Objects.requireNonNull(player, "player");
        UUID uuid = player.getUniqueId();
        CompletableFuture<ActiveClanResult> existing = inFlight.get(uuid);
        if (existing != null && !existing.isDone()) {
            return existing;
        }
        return startOperation(player, false);
    }

    @Override
    public CompletionStage<ActiveClanResult> openSelectionMenu(@NotNull Player player) {
        Objects.requireNonNull(player, "player");
        if (!canChangeSelection(player)) {
            return CompletableFuture.completedFuture(ActiveClanResult.of(ActiveClanStatus.DENIED));
        }
        return startOperation(player, true);
    }

    @Override
    public boolean canChangeSelection(@NotNull Player player) {
        Objects.requireNonNull(player, "player");
        return isSelectionWorld(player);
    }

    @Override
    public void cancelPending(@NotNull UUID playerUuid) {
        releaseObservation(playerUuid);
        cancelInFlight(Objects.requireNonNull(playerUuid, "playerUuid"));
    }

    public void releaseObservation(@NotNull UUID playerUuid) {
        mirrors.findActiveClan(playerUuid).ifPresent(ref -> {
            EventClanStateObserver observer = observers.get(ref.getGroupId());
            if (observer != null) {
                observer.release(ref.getGroupId(), ref.getClanId(), playerUuid);
            }
        });
    }

    private CompletionStage<ActiveClanResult> startOperation(Player player, boolean forceMenu) {
        UUID uuid = player.getUniqueId();
        cancelInFlight(uuid);

        long generation = nextGeneration(uuid);
        CompletableFuture<ActiveClanResult> future = new CompletableFuture<>();
        inFlight.put(uuid, future);

        CompletionStage<Void> kickoff = forceMenu
                ? discoverAndPresent(player, uuid, generation, future, true)
                : restoreOrDiscover(player, uuid, generation, future);

        kickoff.whenComplete((ignored, error) -> {
            if (error != null) {
                completeIfCurrent(uuid, generation, future, ActiveClanResult.of(ActiveClanStatus.UNAVAILABLE));
            }
        });
        return future;
    }

    private void cancelInFlight(UUID uuid) {
        CompletableFuture<ActiveClanResult> previous = inFlight.remove(uuid);
        if (previous != null && !previous.isDone()) {
            nextGeneration(uuid);
            previous.complete(ActiveClanResult.of(ActiveClanStatus.CANCELLED));
        }
    }

    private CompletionStage<Void> restoreOrDiscover(Player player,
                                                    UUID uuid,
                                                    long generation,
                                                    CompletableFuture<ActiveClanResult> future) {
        return store.find(uuid).thenCompose(optional -> {
            if (!isGenerationCurrent(uuid, generation)) {
                return CompletableFuture.completedFuture(null);
            }
            if (!optional.isPresent()) {
                return discoverAndPresent(player, uuid, generation, future, false);
            }
            return revalidatePersisted(player, uuid, generation, future, optional.get());
        });
    }

    private CompletionStage<Void> revalidatePersisted(Player player,
                                                      UUID uuid,
                                                      long generation,
                                                      CompletableFuture<ActiveClanResult> future,
                                                      ActiveClanSelection selection) {
        CompletableFuture<Void> done = new CompletableFuture<>();
        directory.findMembership(uuid, selection.getClanRef()).whenComplete((membership, error) -> {
            if (!isGenerationCurrent(uuid, generation)) {
                done.complete(null);
                return;
            }
            if (error != null) {
                completeIfCurrent(uuid, generation, future, ActiveClanResult.of(ActiveClanStatus.UNAVAILABLE));
                done.complete(null);
                return;
            }
            if (membership == null || !membership.isPresent()) {
                cleanupAbsentThenDiscover(player, uuid, generation, future)
                        .whenComplete((ignored, cleanupError) -> done.complete(null));
                return;
            }
            LeagueClanRef refreshed = membership.get();
            runOnMain(() -> {
                try {
                    if (!isGenerationCurrent(uuid, generation)) {
                        return;
                    }
                    if (!player.isOnline()) {
                        completeIfCurrent(uuid, generation, future,
                                ActiveClanResult.of(ActiveClanStatus.CANCELLED));
                        return;
                    }
                    materializeAndAttach(uuid, generation, future, refreshed);
                } finally {
                    done.complete(null);
                }
            });
        });
        return done;
    }

    private CompletionStage<Void> cleanupAbsentThenDiscover(Player player,
                                                            UUID uuid,
                                                            long generation,
                                                            CompletableFuture<ActiveClanResult> future) {
        return store.delete(uuid).handle((ignored, deleteError) -> deleteError)
                .thenCompose(deleteError -> {
                    CompletableFuture<Void> detached = new CompletableFuture<>();
                    runOnMain(() -> {
                        try {
                            if (isGenerationCurrent(uuid, generation)) {
                                mirrors.detach(uuid);
                            }
                        } finally {
                            detached.complete(null);
                        }
                    });
                    return detached.thenCompose(v -> {
                        if (deleteError != null) {
                            completeIfCurrent(uuid, generation, future,
                                    ActiveClanResult.of(ActiveClanStatus.UNAVAILABLE));
                            return CompletableFuture.completedFuture(null);
                        }
                        return discoverAndPresent(player, uuid, generation, future, false);
                    });
                });
    }

    private CompletionStage<Void> discoverAndPresent(Player player,
                                                     UUID uuid,
                                                     long generation,
                                                     CompletableFuture<ActiveClanResult> future,
                                                     boolean forceMenu) {
        CompletableFuture<Void> done = new CompletableFuture<>();
        directory.findMemberships(uuid).whenComplete((memberships, error) -> {
            if (!isGenerationCurrent(uuid, generation)) {
                done.complete(null);
                return;
            }
            if (error != null) {
                completeIfCurrent(uuid, generation, future, ActiveClanResult.of(ActiveClanStatus.UNAVAILABLE));
                done.complete(null);
                return;
            }
            List<LeagueClanRef> found = memberships == null ? Collections.emptyList() : memberships;
            if (found.isEmpty()) {
                completeIfCurrent(uuid, generation, future, ActiveClanResult.of(ActiveClanStatus.NO_CLAN));
                done.complete(null);
                return;
            }
            if (!forceMenu && found.size() == 1) {
                if (!isSelectionWorld(player)) {
                    completeIfCurrent(uuid, generation, future, ActiveClanResult.of(ActiveClanStatus.DENIED));
                    done.complete(null);
                    return;
                }
                persistAndAttach(player, uuid, generation, future, found.get(0))
                        .whenComplete((ignored, persistError) -> done.complete(null));
                return;
            }
            if (!isSelectionWorld(player)) {
                completeIfCurrent(uuid, generation, future, ActiveClanResult.of(ActiveClanStatus.DENIED));
                done.complete(null);
                return;
            }
            openMenu(player, uuid, generation, future, found);
            done.complete(null);
        });
        return done;
    }

    private void openMenu(Player player,
                          UUID uuid,
                          long generation,
                          CompletableFuture<ActiveClanResult> future,
                          List<LeagueClanRef> memberships) {
        runOnMain(() -> {
            if (!isGenerationCurrent(uuid, generation)) {
                return;
            }
            if (!player.isOnline()) {
                completeIfCurrent(uuid, generation, future, ActiveClanResult.of(ActiveClanStatus.CANCELLED));
                return;
            }
            presenter.open(
                    player,
                    generation,
                    memberships,
                    (clickedGeneration, selected) ->
                            handleSelection(player, uuid, clickedGeneration, future, selected),
                    cancelledGeneration -> {
                        if (cancelledGeneration == generation) {
                            completeIfCurrent(uuid, generation, future,
                                    ActiveClanResult.of(ActiveClanStatus.CANCELLED));
                        }
                    });
        });
    }

    private void handleSelection(Player player,
                                 UUID uuid,
                                 long generation,
                                 CompletableFuture<ActiveClanResult> future,
                                 LeagueClanRef selected) {
        if (!isGenerationCurrent(uuid, generation)) {
            return;
        }
        if (!player.isOnline()) {
            completeIfCurrent(uuid, generation, future, ActiveClanResult.of(ActiveClanStatus.CANCELLED));
            return;
        }
        if (!isSelectionWorld(player)) {
            completeIfCurrent(uuid, generation, future, ActiveClanResult.of(ActiveClanStatus.DENIED));
            return;
        }
        directory.findMembership(uuid, selected).whenComplete((membership, error) -> {
            if (!isGenerationCurrent(uuid, generation)) {
                return;
            }
            if (error != null) {
                completeIfCurrent(uuid, generation, future, ActiveClanResult.of(ActiveClanStatus.UNAVAILABLE));
                return;
            }
            if (membership == null || !membership.isPresent()) {
                completeIfCurrent(uuid, generation, future, ActiveClanResult.of(ActiveClanStatus.NO_CLAN));
                return;
            }
            persistAndAttach(player, uuid, generation, future, membership.get());
        });
    }

    private CompletionStage<Void> persistAndAttach(Player player,
                                                   UUID uuid,
                                                   long generation,
                                                   CompletableFuture<ActiveClanResult> future,
                                                   LeagueClanRef ref) {
        CompletableFuture<Void> done = new CompletableFuture<>();
        ActiveClanSelection selection = new ActiveClanSelection(uuid, ref, System.currentTimeMillis());
        store.save(selection).whenComplete((ignored, error) -> {
            if (!isGenerationCurrent(uuid, generation)) {
                done.complete(null);
                return;
            }
            if (error != null) {
                completeIfCurrent(uuid, generation, future, ActiveClanResult.of(ActiveClanStatus.UNAVAILABLE));
                done.complete(null);
                return;
            }
            runOnMain(() -> {
                try {
                    if (!isGenerationCurrent(uuid, generation)) {
                        return;
                    }
                    if (!player.isOnline()) {
                        completeIfCurrent(uuid, generation, future,
                                ActiveClanResult.of(ActiveClanStatus.CANCELLED));
                        return;
                    }
                    materializeAndAttach(uuid, generation, future, ref);
                } finally {
                    done.complete(null);
                }
            });
        });
        return done;
    }

    private void materializeAndAttach(UUID uuid,
                                      long generation,
                                      CompletableFuture<ActiveClanResult> future,
                                      LeagueClanRef ref) {
        EventClanStateObserver observer = observers.get(ref.getGroupId());
        if (observer == null) {
            mirrors.attach(uuid, ref);
            completeIfCurrent(uuid, generation, future, ActiveClanResult.ready(ref));
            return;
        }
        observer.observeAndLoad(ref.getGroupId(), ref.getClanId(), uuid).whenComplete((snapshot, error) -> {
            if (!isGenerationCurrent(uuid, generation)) {
                return;
            }
            if (error != null || snapshot == null || !mirrors.isReadable(ref.getGroupId(), ref.getClanId())) {
                completeIfCurrent(uuid, generation, future, ActiveClanResult.of(ActiveClanStatus.UNAVAILABLE));
                return;
            }
            runOnMain(() -> {
                mirrors.attach(uuid, ref);
                completeIfCurrent(uuid, generation, future, ActiveClanResult.ready(ref));
            });
        });
    }

    private long nextGeneration(UUID uuid) {
        return generations.computeIfAbsent(uuid, key -> new AtomicLong(0L)).incrementAndGet();
    }

    private boolean isGenerationCurrent(UUID uuid, long generation) {
        AtomicLong current = generations.get(uuid);
        return current != null && current.get() == generation;
    }

    private void completeIfCurrent(UUID uuid,
                                   long generation,
                                   CompletableFuture<ActiveClanResult> future,
                                   ActiveClanResult result) {
        if (!isGenerationCurrent(uuid, generation)) {
            return;
        }
        if (future.complete(result)) {
            inFlight.remove(uuid, future);
        }
    }

    private boolean isSelectionWorld(Player player) {
        return selectionWorlds.contains(player.getWorld().getName());
    }

    private void runOnMain(Runnable action) {
        mainThread.execute(action);
    }
}

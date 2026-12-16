package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import net.sacredlabyrinth.phaed.simpleclans.activeclan.api.ActiveClanResult;
import net.sacredlabyrinth.phaed.simpleclans.activeclan.api.ActiveClanService;
import net.sacredlabyrinth.phaed.simpleclans.activeclan.api.ActiveClanStatus;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiConsumer;
import java.util.function.LongConsumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DefaultActiveClanServiceTest {

    private static final String ALLOWED_WORLD = "events";
    private static final String OTHER_WORLD = "world";

    private RemoteClanDirectory directory;
    private ActiveClanSelectionStore store;
    private ActiveClanMirrorRegistry mirrors;
    private CapturingPresenter presenter;
    private ActiveClanService service;
    private UUID playerUuid;
    private Player player;

    @BeforeEach
    void setUp() {
        directory = mock(RemoteClanDirectory.class);
        store = mock(ActiveClanSelectionStore.class);
        mirrors = mock(ActiveClanMirrorRegistry.class);
        presenter = new CapturingPresenter();
        playerUuid = UUID.randomUUID();
        player = onlinePlayer(playerUuid, ALLOWED_WORLD);

        Set<String> worlds = new HashSet<>(Collections.singleton(ALLOWED_WORLD));
        service = new DefaultActiveClanService(
                directory, store, mirrors, presenter, Runnable::run, worlds);
    }

    // --- Restoration / discovery matrix ---

    @Test
    void validPersistedSelectionQueriesOneOriginAndMaterializesReady() {
        LeagueClanRef persisted = ref("survival", 10L, "ALPHA", "Alpha");
        LeagueClanRef refreshed = ref("survival", 10L, "ALPHA", "Alpha Renamed");
        when(store.find(playerUuid)).thenReturn(completed(Optional.of(
                new ActiveClanSelection(playerUuid, persisted, 1000L))));
        when(directory.findMembership(playerUuid, persisted))
                .thenReturn(completed(Optional.of(refreshed)));
        when(mirrors.attach(eq(playerUuid), eq(refreshed))).thenReturn(null);
        when(mirrors.findActiveClan(playerUuid)).thenReturn(Optional.of(refreshed));

        ActiveClanResult result = join(service.ensureActiveClan(player));

        assertEquals(ActiveClanStatus.READY, result.getStatus());
        assertEquals(Optional.of(refreshed), result.getClanRef());
        verify(directory).findMembership(playerUuid, persisted);
        verify(directory, never()).findMemberships(any());
        verify(mirrors).attach(playerUuid, refreshed);
        verify(store, never()).delete(any());
    }

    @Test
    void confirmedAbsenceDeletesSelectionDetachesAndRediscoversNoClan() {
        LeagueClanRef persisted = ref("survival", 10L, "ALPHA", "Alpha");
        when(store.find(playerUuid)).thenReturn(completed(Optional.of(
                new ActiveClanSelection(playerUuid, persisted, 1000L))));
        when(directory.findMembership(playerUuid, persisted))
                .thenReturn(completed(Optional.empty()));
        when(store.delete(playerUuid)).thenReturn(completed(null));
        when(directory.findMemberships(playerUuid))
                .thenReturn(completed(Collections.emptyList()));

        ActiveClanResult result = join(service.ensureActiveClan(player));

        assertEquals(ActiveClanStatus.NO_CLAN, result.getStatus());
        verify(store).delete(playerUuid);
        verify(mirrors).detach(playerUuid);
        verify(directory).findMemberships(playerUuid);
        verify(mirrors, never()).attach(any(), any());
    }

    @Test
    void transientErrorPreservesSelectionAndMirrorAsUnavailable() {
        LeagueClanRef persisted = ref("survival", 10L, "ALPHA", "Alpha");
        when(store.find(playerUuid)).thenReturn(completed(Optional.of(
                new ActiveClanSelection(playerUuid, persisted, 1000L))));
        when(directory.findMembership(playerUuid, persisted))
                .thenReturn(failed(new RemoteClanDirectoryException("down")));
        when(mirrors.findActiveClan(playerUuid)).thenReturn(Optional.of(persisted));

        ActiveClanResult result = join(service.ensureActiveClan(player));

        assertEquals(ActiveClanStatus.UNAVAILABLE, result.getStatus());
        verify(store, never()).delete(any());
        verify(mirrors, never()).detach(any());
        verify(mirrors, never()).attach(any(), any());
        assertEquals(Optional.of(persisted), service.getActiveClan(playerUuid));
    }

    @Test
    void zeroMembershipsReturnsNoClan() {
        when(store.find(playerUuid)).thenReturn(completed(Optional.empty()));
        when(directory.findMemberships(playerUuid))
                .thenReturn(completed(Collections.emptyList()));

        ActiveClanResult result = join(service.ensureActiveClan(player));

        assertEquals(ActiveClanStatus.NO_CLAN, result.getStatus());
        assertFalse(result.getClanRef().isPresent());
        assertFalse(presenter.wasOpened());
    }

    @Test
    void oneMembershipAutoSelectsOnlyInAllowedWorld() {
        LeagueClanRef only = ref("survival", 10L, "ALPHA", "Alpha");
        when(store.find(playerUuid)).thenReturn(completed(Optional.empty()));
        when(directory.findMemberships(playerUuid))
                .thenReturn(completed(Collections.singletonList(only)));
        when(store.save(any())).thenReturn(completed(null));
        when(mirrors.attach(eq(playerUuid), eq(only))).thenReturn(null);

        ActiveClanResult result = join(service.ensureActiveClan(player));

        assertEquals(ActiveClanStatus.READY, result.getStatus());
        assertEquals(Optional.of(only), result.getClanRef());
        verify(store).save(any());
        verify(mirrors).attach(playerUuid, only);
        assertFalse(presenter.wasOpened());
    }

    @Test
    void oneMembershipOutsideSelectionWorldIsDenied() {
        player = onlinePlayer(playerUuid, OTHER_WORLD);
        LeagueClanRef only = ref("survival", 10L, "ALPHA", "Alpha");
        when(store.find(playerUuid)).thenReturn(completed(Optional.empty()));
        when(directory.findMemberships(playerUuid))
                .thenReturn(completed(Collections.singletonList(only)));

        ActiveClanResult result = join(service.ensureActiveClan(player));

        assertEquals(ActiveClanStatus.DENIED, result.getStatus());
        verify(store, never()).save(any());
        verify(mirrors, never()).attach(any(), any());
        assertFalse(presenter.wasOpened());
    }

    @Test
    void multipleMembershipsOpenMenuOnlyInAllowedWorld() {
        List<LeagueClanRef> memberships = Arrays.asList(
                ref("survival", 10L, "ALPHA", "Alpha"),
                ref("oneblock", 20L, "BETA", "Beta"));
        when(store.find(playerUuid)).thenReturn(completed(Optional.empty()));
        when(directory.findMemberships(playerUuid)).thenReturn(completed(memberships));

        CompletionStage<ActiveClanResult> stage = service.ensureActiveClan(player);

        assertFalse(stage.toCompletableFuture().isDone());
        assertTrue(presenter.wasOpened());
        assertEquals(2, presenter.lastMemberships().size());
    }

    @Test
    void multipleMembershipsOutsideSelectionWorldIsDenied() {
        player = onlinePlayer(playerUuid, OTHER_WORLD);
        List<LeagueClanRef> memberships = Arrays.asList(
                ref("survival", 10L, "ALPHA", "Alpha"),
                ref("oneblock", 20L, "BETA", "Beta"));
        when(store.find(playerUuid)).thenReturn(completed(Optional.empty()));
        when(directory.findMemberships(playerUuid)).thenReturn(completed(memberships));

        ActiveClanResult result = join(service.ensureActiveClan(player));

        assertEquals(ActiveClanStatus.DENIED, result.getStatus());
        assertFalse(presenter.wasOpened());
    }

    @Test
    void sqliteFailureOnFirstSelectionLeavesWithoutActive() {
        LeagueClanRef only = ref("survival", 10L, "ALPHA", "Alpha");
        when(store.find(playerUuid)).thenReturn(completed(Optional.empty()));
        when(directory.findMemberships(playerUuid))
                .thenReturn(completed(Collections.singletonList(only)));
        when(store.save(any())).thenReturn(failed(new IllegalStateException("sqlite down")));

        ActiveClanResult result = join(service.ensureActiveClan(player));

        assertEquals(ActiveClanStatus.UNAVAILABLE, result.getStatus());
        verify(mirrors, never()).attach(any(), any());
        assertFalse(service.getActiveClan(playerUuid).isPresent());
    }

    @Test
    void sqliteFailureOnSwapPreservesPreviousActive() {
        LeagueClanRef previous = ref("survival", 10L, "ALPHA", "Alpha");
        LeagueClanRef next = ref("oneblock", 20L, "BETA", "Beta");
        when(mirrors.findActiveClan(playerUuid)).thenReturn(Optional.of(previous));
        when(store.find(playerUuid)).thenReturn(completed(Optional.empty()));
        when(directory.findMemberships(playerUuid))
                .thenReturn(completed(Arrays.asList(previous, next)));

        CompletionStage<ActiveClanResult> stage = service.ensureActiveClan(player);
        assertTrue(presenter.wasOpened());

        when(directory.findMembership(playerUuid, next))
                .thenReturn(completed(Optional.of(next)));
        when(store.save(any())).thenReturn(failed(new IllegalStateException("sqlite down")));

        presenter.select(next);

        ActiveClanResult result = join(stage);
        assertEquals(ActiveClanStatus.UNAVAILABLE, result.getStatus());
        verify(mirrors, never()).attach(eq(playerUuid), eq(next));
        assertEquals(Optional.of(previous), service.getActiveClan(playerUuid));
    }

    @Test
    void restoringValidPersistedChoiceDoesNotDependOnSelectionWorld() {
        player = onlinePlayer(playerUuid, OTHER_WORLD);
        LeagueClanRef persisted = ref("survival", 10L, "ALPHA", "Alpha");
        when(store.find(playerUuid)).thenReturn(completed(Optional.of(
                new ActiveClanSelection(playerUuid, persisted, 1000L))));
        when(directory.findMembership(playerUuid, persisted))
                .thenReturn(completed(Optional.of(persisted)));
        when(mirrors.attach(eq(playerUuid), eq(persisted))).thenReturn(null);

        ActiveClanResult result = join(service.ensureActiveClan(player));

        assertEquals(ActiveClanStatus.READY, result.getStatus());
        verify(mirrors).attach(playerUuid, persisted);
    }

    @Test
    void getActiveClanQueriesOnlyMirrorRegistry() {
        LeagueClanRef active = ref("survival", 10L, "ALPHA", "Alpha");
        when(mirrors.findActiveClan(playerUuid)).thenReturn(Optional.of(active));

        assertEquals(Optional.of(active), service.getActiveClan(playerUuid));
        verify(mirrors).findActiveClan(playerUuid);
        verify(store, never()).find(any());
        verify(directory, never()).findMemberships(any());
        verify(directory, never()).findMembership(any(), any());
    }

    @Test
    void canChangeSelectionRequiresAllowedWorld() {
        assertTrue(service.canChangeSelection(player));
        assertFalse(service.canChangeSelection(onlinePlayer(playerUuid, OTHER_WORLD)));
    }

    @Test
    void openSelectionMenuOutsideWorldIsDenied() {
        player = onlinePlayer(playerUuid, OTHER_WORLD);

        ActiveClanResult result = join(service.openSelectionMenu(player));

        assertEquals(ActiveClanStatus.DENIED, result.getStatus());
        verify(directory, never()).findMemberships(any());
        assertFalse(presenter.wasOpened());
    }

    @Test
    void openSelectionMenuForcesMenuPathEvenForSingleMembership() {
        LeagueClanRef only = ref("survival", 10L, "ALPHA", "Alpha");
        when(directory.findMemberships(playerUuid))
                .thenReturn(completed(Collections.singletonList(only)));

        CompletionStage<ActiveClanResult> stage = service.openSelectionMenu(player);

        assertFalse(stage.toCompletableFuture().isDone());
        assertTrue(presenter.wasOpened());
        assertEquals(1, presenter.lastMemberships().size());
        verify(store, never()).find(any());
    }

    // --- Concurrency / generations ---

    @Test
    void twoEnsureCallsReturnSamePendingOperation() {
        CompletableFuture<Optional<ActiveClanSelection>> pendingFind = new CompletableFuture<>();
        when(store.find(playerUuid)).thenReturn(pendingFind);

        CompletionStage<ActiveClanResult> first = service.ensureActiveClan(player);
        CompletionStage<ActiveClanResult> second = service.ensureActiveClan(player);

        assertSame(first, second);
        assertFalse(first.toCompletableFuture().isDone());
        verify(store, times(1)).find(playerUuid);

        when(directory.findMemberships(playerUuid))
                .thenReturn(completed(Collections.emptyList()));
        pendingFind.complete(Optional.empty());
        assertEquals(ActiveClanStatus.NO_CLAN, join(first).getStatus());
    }

    @Test
    void stageStaysPendingWhileMenuIsOpen() {
        List<LeagueClanRef> memberships = Arrays.asList(
                ref("survival", 10L, "ALPHA", "Alpha"),
                ref("oneblock", 20L, "BETA", "Beta"));
        when(store.find(playerUuid)).thenReturn(completed(Optional.empty()));
        when(directory.findMemberships(playerUuid)).thenReturn(completed(memberships));

        CompletionStage<ActiveClanResult> stage = service.ensureActiveClan(player);

        assertFalse(stage.toCompletableFuture().isDone());
        assertTrue(presenter.wasOpened());
    }

    @Test
    void selectionCompletesReady() {
        LeagueClanRef alpha = ref("survival", 10L, "ALPHA", "Alpha");
        LeagueClanRef beta = ref("oneblock", 20L, "BETA", "Beta");
        when(store.find(playerUuid)).thenReturn(completed(Optional.empty()));
        when(directory.findMemberships(playerUuid))
                .thenReturn(completed(Arrays.asList(alpha, beta)));
        when(directory.findMembership(playerUuid, beta))
                .thenReturn(completed(Optional.of(beta)));
        when(store.save(any())).thenReturn(completed(null));
        when(mirrors.attach(eq(playerUuid), eq(beta))).thenReturn(null);

        CompletionStage<ActiveClanResult> stage = service.ensureActiveClan(player);
        presenter.select(beta);

        ActiveClanResult result = join(stage);
        assertEquals(ActiveClanStatus.READY, result.getStatus());
        assertEquals(Optional.of(beta), result.getClanRef());
        ArgumentCaptor<ActiveClanSelection> saved = ArgumentCaptor.forClass(ActiveClanSelection.class);
        verify(store).save(saved.capture());
        assertEquals(beta, saved.getValue().getClanRef());
        verify(mirrors).attach(playerUuid, beta);
    }

    @Test
    void closeOrQuitCompletesCancelled() {
        List<LeagueClanRef> memberships = Arrays.asList(
                ref("survival", 10L, "ALPHA", "Alpha"),
                ref("oneblock", 20L, "BETA", "Beta"));
        when(store.find(playerUuid)).thenReturn(completed(Optional.empty()));
        when(directory.findMemberships(playerUuid)).thenReturn(completed(memberships));

        CompletionStage<ActiveClanResult> stage = service.ensureActiveClan(player);
        presenter.cancel();

        assertEquals(ActiveClanStatus.CANCELLED, join(stage).getStatus());
        verify(store, never()).save(any());
        verify(mirrors, never()).attach(any(), any());
    }

    @Test
    void newMenuInvalidatesPreviousGeneration() {
        List<LeagueClanRef> memberships = Arrays.asList(
                ref("survival", 10L, "ALPHA", "Alpha"),
                ref("oneblock", 20L, "BETA", "Beta"));
        when(store.find(playerUuid)).thenReturn(completed(Optional.empty()));
        when(directory.findMemberships(playerUuid)).thenReturn(completed(memberships));

        CompletionStage<ActiveClanResult> first = service.ensureActiveClan(player);
        long firstGeneration = presenter.lastGeneration();
        BiConsumer<Long, LeagueClanRef> firstSelect = presenter.lastSelect();

        when(directory.findMemberships(playerUuid)).thenReturn(completed(memberships));
        CompletionStage<ActiveClanResult> second = service.openSelectionMenu(player);

        assertEquals(ActiveClanStatus.CANCELLED, join(first).getStatus());
        assertNotSame(first, second);
        assertFalse(second.toCompletableFuture().isDone());
        assertTrue(presenter.lastGeneration() > firstGeneration);

        when(directory.findMembership(any(), any()))
                .thenReturn(completed(Optional.of(memberships.get(0))));
        when(store.save(any())).thenReturn(completed(null));
        firstSelect.accept(firstGeneration, memberships.get(0));

        verify(store, never()).save(any());
        verify(mirrors, never()).attach(any(), any());
        assertFalse(second.toCompletableFuture().isDone());
    }

    @Test
    void staleRemoteResultDoesNotPersistOrMaterialize() {
        CompletableFuture<List<LeagueClanRef>> pendingDiscovery = new CompletableFuture<>();
        when(store.find(playerUuid)).thenReturn(completed(Optional.empty()));
        when(directory.findMemberships(playerUuid)).thenReturn(pendingDiscovery);

        CompletionStage<ActiveClanResult> first = service.ensureActiveClan(player);

        List<LeagueClanRef> memberships = Arrays.asList(
                ref("survival", 10L, "ALPHA", "Alpha"),
                ref("oneblock", 20L, "BETA", "Beta"));
        when(directory.findMemberships(playerUuid)).thenReturn(completed(memberships));
        CompletionStage<ActiveClanResult> second = service.openSelectionMenu(player);

        assertEquals(ActiveClanStatus.CANCELLED, join(first).getStatus());

        pendingDiscovery.complete(Collections.singletonList(
                ref("survival", 10L, "ALPHA", "Alpha")));

        verify(store, never()).save(any());
        verify(mirrors, never()).attach(any(), any());
        assertFalse(second.toCompletableFuture().isDone());
        assertTrue(presenter.wasOpened());
    }

    @Test
    void clickRevalidatesOnlineWorldAndExactMembership() {
        LeagueClanRef alpha = ref("survival", 10L, "ALPHA", "Alpha");
        LeagueClanRef beta = ref("oneblock", 20L, "BETA", "Beta");
        when(store.find(playerUuid)).thenReturn(completed(Optional.empty()));
        when(directory.findMemberships(playerUuid))
                .thenReturn(completed(Arrays.asList(alpha, beta)));

        CompletionStage<ActiveClanResult> stage = service.ensureActiveClan(player);

        when(player.isOnline()).thenReturn(false);
        presenter.select(beta);
        assertEquals(ActiveClanStatus.CANCELLED, join(stage).getStatus());
        verify(directory, never()).findMembership(any(), any());

        // fresh operation: offline world check path already covered; now world change
        player = onlinePlayer(playerUuid, ALLOWED_WORLD);
        when(store.find(playerUuid)).thenReturn(completed(Optional.empty()));
        when(directory.findMemberships(playerUuid))
                .thenReturn(completed(Arrays.asList(alpha, beta)));
        CompletionStage<ActiveClanResult> stage2 = service.ensureActiveClan(player);

        World other = mock(World.class);
        when(other.getName()).thenReturn(OTHER_WORLD);
        when(player.getWorld()).thenReturn(other);
        presenter.select(beta);

        assertEquals(ActiveClanStatus.DENIED, join(stage2).getStatus());
        verify(store, never()).save(any());

        // membership absence on click
        player = onlinePlayer(playerUuid, ALLOWED_WORLD);
        when(store.find(playerUuid)).thenReturn(completed(Optional.empty()));
        when(directory.findMemberships(playerUuid))
                .thenReturn(completed(Arrays.asList(alpha, beta)));
        when(directory.findMembership(playerUuid, beta))
                .thenReturn(completed(Optional.empty()));
        CompletionStage<ActiveClanResult> stage3 = service.ensureActiveClan(player);
        presenter.select(beta);

        assertEquals(ActiveClanStatus.NO_CLAN, join(stage3).getStatus());
        verify(store, never()).save(any());
        verify(mirrors, never()).attach(eq(playerUuid), eq(beta));
    }

    @Test
    void selectionPersistHappensBeforeMirrorReplace() {
        LeagueClanRef alpha = ref("survival", 10L, "ALPHA", "Alpha");
        LeagueClanRef beta = ref("oneblock", 20L, "BETA", "Beta");
        when(store.find(playerUuid)).thenReturn(completed(Optional.empty()));
        when(directory.findMemberships(playerUuid))
                .thenReturn(completed(Arrays.asList(alpha, beta)));
        when(directory.findMembership(playerUuid, beta))
                .thenReturn(completed(Optional.of(beta)));

        AtomicReference<Boolean> savedBeforeAttach = new AtomicReference<>(false);
        when(store.save(any())).thenAnswer(invocation -> {
            savedBeforeAttach.set(true);
            return completed(null);
        });
        when(mirrors.attach(eq(playerUuid), eq(beta))).thenAnswer(invocation -> {
            assertTrue(savedBeforeAttach.get(), "persist must happen before attach");
            return null;
        });

        CompletionStage<ActiveClanResult> stage = service.ensureActiveClan(player);
        presenter.select(beta);

        assertEquals(ActiveClanStatus.READY, join(stage).getStatus());
    }

    // --- helpers ---

    private static Player onlinePlayer(UUID uuid, String worldName) {
        Player mockPlayer = mock(Player.class);
        World world = mock(World.class);
        when(world.getName()).thenReturn(worldName);
        when(mockPlayer.getUniqueId()).thenReturn(uuid);
        when(mockPlayer.isOnline()).thenReturn(true);
        when(mockPlayer.getWorld()).thenReturn(world);
        return mockPlayer;
    }

    private static LeagueClanRef ref(String groupId, long clanId, String tag, String name) {
        return new LeagueClanRef(groupId, clanId, tag, name);
    }

    private static <T> CompletionStage<T> completed(T value) {
        return CompletableFuture.completedFuture(value);
    }

    private static <T> CompletionStage<T> failed(Throwable error) {
        CompletableFuture<T> future = new CompletableFuture<>();
        future.completeExceptionally(error);
        return future;
    }

    private static ActiveClanResult join(CompletionStage<ActiveClanResult> stage) {
        try {
            return stage.toCompletableFuture().get(5, TimeUnit.SECONDS);
        } catch (Exception ex) {
            throw new AssertionError("stage did not complete", ex);
        }
    }

    private static final class CapturingPresenter implements ActiveClanSelectionPresenter {
        private boolean opened;
        private long generation;
        private List<LeagueClanRef> memberships = Collections.emptyList();
        private BiConsumer<Long, LeagueClanRef> onSelect;
        private LongConsumer onCancel;

        @Override
        public void open(Player player,
                         long generation,
                         List<LeagueClanRef> memberships,
                         BiConsumer<Long, LeagueClanRef> onSelect,
                         LongConsumer onCancel) {
            this.opened = true;
            this.generation = generation;
            this.memberships = memberships;
            this.onSelect = onSelect;
            this.onCancel = onCancel;
        }

        boolean wasOpened() {
            return opened;
        }

        long lastGeneration() {
            return generation;
        }

        List<LeagueClanRef> lastMemberships() {
            return memberships;
        }

        BiConsumer<Long, LeagueClanRef> lastSelect() {
            return onSelect;
        }

        void select(LeagueClanRef ref) {
            onSelect.accept(generation, ref);
        }

        void cancel() {
            onCancel.accept(generation);
        }
    }
}

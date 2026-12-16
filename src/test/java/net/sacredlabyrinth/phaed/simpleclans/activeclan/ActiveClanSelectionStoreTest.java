package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ActiveClanSelectionStoreTest {

    @TempDir
    Path tempDir;

    private String jdbcUrl;
    private ExecutorService executor;
    private ActiveClanSelectionStore store;

    @BeforeEach
    void setUp() {
        File dbFile = tempDir.resolve("active-clans.db").toFile();
        jdbcUrl = "jdbc:sqlite:" + dbFile.getAbsolutePath();
        executor = Executors.newSingleThreadExecutor();
        store = new ActiveClanSelectionStore(jdbcUrl, executor);
    }

    @AfterEach
    void tearDown() {
        store.close();
    }

    @Test
    void createsSchemaIdempotentlyAcrossMultipleStoresOnSameFile() {
        ExecutorService secondExecutor = Executors.newSingleThreadExecutor();
        ActiveClanSelectionStore second = new ActiveClanSelectionStore(jdbcUrl, secondExecutor);

        try {
            UUID player = UUID.randomUUID();
            Optional<ActiveClanSelection> found = second.find(player).toCompletableFuture().join();
            assertFalse(found.isPresent());
        } finally {
            second.close();
        }
    }

    @Test
    void findReturnsEmptyWhenNoSelectionPersisted() {
        Optional<ActiveClanSelection> found = store.find(UUID.randomUUID()).toCompletableFuture().join();

        assertFalse(found.isPresent());
    }

    @Test
    void saveThenFindReturnsInsertedSelection() {
        UUID player = UUID.randomUUID();
        LeagueClanRef ref = new LeagueClanRef("survival", 10L, "ALPHA", "Alpha Clan");
        ActiveClanSelection selection = new ActiveClanSelection(player, ref, 1000L);

        store.save(selection).toCompletableFuture().join();
        Optional<ActiveClanSelection> found = store.find(player).toCompletableFuture().join();

        assertTrue(found.isPresent());
        assertEquals(player, found.get().getPlayerUuid());
        assertEquals("survival", found.get().getClanRef().getGroupId());
        assertEquals(10L, found.get().getClanRef().getClanId());
        assertEquals(1000L, found.get().getSelectedAt());
    }

    @Test
    void saveTwiceUpdatesExistingSelectionInsteadOfInserting() {
        UUID player = UUID.randomUUID();
        store.save(new ActiveClanSelection(player,
                new LeagueClanRef("survival", 10L, "ALPHA", "Alpha Clan"), 1000L)).toCompletableFuture().join();

        store.save(new ActiveClanSelection(player,
                new LeagueClanRef("oneblock", 20L, "BETA", "Beta Clan"), 2000L)).toCompletableFuture().join();

        Optional<ActiveClanSelection> found = store.find(player).toCompletableFuture().join();

        assertTrue(found.isPresent());
        assertEquals("oneblock", found.get().getClanRef().getGroupId());
        assertEquals(20L, found.get().getClanRef().getClanId());
        assertEquals(2000L, found.get().getSelectedAt());
    }

    @Test
    void snapshotsAreSavedAndRestoredExactly() {
        UUID player = UUID.randomUUID();
        LeagueClanRef ref = new LeagueClanRef("survival", 10L, "ALPHA", "Alpha Clan Display Name");
        store.save(new ActiveClanSelection(player, ref, 1000L)).toCompletableFuture().join();

        Optional<ActiveClanSelection> found = store.find(player).toCompletableFuture().join();

        assertTrue(found.isPresent());
        assertEquals("ALPHA", found.get().getClanRef().getClanTagSnapshot());
        assertEquals("Alpha Clan Display Name", found.get().getClanRef().getClanNameSnapshot());
    }

    @Test
    void deleteRemovesPersistedSelection() {
        UUID player = UUID.randomUUID();
        store.save(new ActiveClanSelection(player,
                new LeagueClanRef("survival", 10L, "ALPHA", "Alpha Clan"), 1000L)).toCompletableFuture().join();

        store.delete(player).toCompletableFuture().join();
        Optional<ActiveClanSelection> found = store.find(player).toCompletableFuture().join();

        assertFalse(found.isPresent());
    }

    @Test
    void deleteOfMissingPlayerIsNoOp() {
        UUID player = UUID.randomUUID();

        store.delete(player).toCompletableFuture().join();
    }

    @Test
    void restartReconstructsPreviousSelectionFromSameFile() {
        UUID player = UUID.randomUUID();
        store.save(new ActiveClanSelection(player,
                new LeagueClanRef("survival", 10L, "ALPHA", "Alpha Clan"), 1000L)).toCompletableFuture().join();
        store.close();

        ExecutorService restartExecutor = Executors.newSingleThreadExecutor();
        ActiveClanSelectionStore restarted = new ActiveClanSelectionStore(jdbcUrl, restartExecutor);
        try {
            Optional<ActiveClanSelection> found = restarted.find(player).toCompletableFuture().join();

            assertTrue(found.isPresent());
            assertEquals("survival", found.get().getClanRef().getGroupId());
            assertEquals(10L, found.get().getClanRef().getClanId());
        } finally {
            restarted.close();
        }
    }

    @Test
    void operationsAfterCloseFailExplicitly() {
        store.close();

        CompletionException findEx = assertThrows(CompletionException.class,
                () -> store.find(UUID.randomUUID()).toCompletableFuture().join());
        assertTrue(findEx.getCause() instanceof IllegalStateException);

        CompletionException saveEx = assertThrows(CompletionException.class,
                () -> store.save(new ActiveClanSelection(UUID.randomUUID(),
                        new LeagueClanRef("survival", 10L, "ALPHA", "Alpha Clan"), 1000L))
                        .toCompletableFuture().join());
        assertTrue(saveEx.getCause() instanceof IllegalStateException);

        CompletionException deleteEx = assertThrows(CompletionException.class,
                () -> store.delete(UUID.randomUUID()).toCompletableFuture().join());
        assertTrue(deleteEx.getCause() instanceof IllegalStateException);
    }

    @Test
    void writeFailurePropagatesExceptionallyToCaller() throws Exception {
        try (Connection connection = DriverManager.getConnection(jdbcUrl);
             Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE sc_active_clan_selection;");
        }

        CompletionException ex = assertThrows(CompletionException.class,
                () -> store.save(new ActiveClanSelection(UUID.randomUUID(),
                        new LeagueClanRef("survival", 10L, "ALPHA", "Alpha Clan"), 1000L))
                        .toCompletableFuture().join());

        assertTrue(ex.getCause() instanceof IllegalStateException);
    }
}

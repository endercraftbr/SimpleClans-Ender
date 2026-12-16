package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsRequest;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsResult;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LeagueModuleTest {

    @TempDir
    Path tempDir;

    @Test
    public void coreCreatesSchemaAndStartsAvailable() throws Exception {
        LeagueTestSupport.SqliteMemoryBackend backend = new LeagueTestSupport.SqliteMemoryBackend();
        LeagueTestSupport.StartedModule started = LeagueTestSupport.startModule(
                tempDir, LeagueRole.CORE, "core-1", null, backend);

        assertTrue(started.module.start());
        assertTrue(started.module.isAvailable());
        assertNotNull(started.module.getManager());
        assertNotNull(started.module.getPointsService());
        assertNotNull(started.module.getGroupRegistry());
        assertEquals(LeagueRole.CORE, started.module.getRole());
        started.module.close();
    }

    @Test
    public void coreUnavailableWhenBackendFails() throws Exception {
        LeagueTestSupport.StartedModule started = LeagueTestSupport.startModule(
                tempDir, LeagueRole.CORE, "core-1", null, new LeagueTestSupport.FailingBackend());

        assertFalse(started.module.start());
        assertFalse(started.module.isAvailable());
        assertNull(started.module.getPointsService());
    }

    @Test
    public void nodeStartsWhenSchemaExists() throws Exception {
        LeagueTestSupport.SqliteMemoryBackend backend = new LeagueTestSupport.SqliteMemoryBackend();
        new LeagueStorage(backend).createTables();
        LeagueTestSupport.StartedModule started = LeagueTestSupport.startModule(
                tempDir, LeagueRole.NODE, "node-1", "survival", backend);

        assertTrue(started.module.start());
        assertTrue(started.module.isAvailable());
        assertNotNull(started.module.getPointsService());
        started.module.close();
    }

    @Test
    public void nodeDisabledWhenSchemaMissing() throws Exception {
        LeagueTestSupport.SqliteMemoryBackend backend = new LeagueTestSupport.SqliteMemoryBackend();
        LeagueTestSupport.StartedModule started = LeagueTestSupport.startModule(
                tempDir, LeagueRole.NODE, "node-1", "survival", backend);

        assertFalse(started.module.start());
        assertFalse(started.module.isAvailable());
        assertNull(started.module.getManager());
    }

    @Test
    public void nodeRejectsForeignGroupThroughService() throws Exception {
        LeagueTestSupport.SqliteMemoryBackend backend = new LeagueTestSupport.SqliteMemoryBackend();
        LeagueStorage storage = new LeagueStorage(backend);
        storage.createTables();
        LeagueTestSupport.seedMonthlyPeriod(storage);

        LeagueTestSupport.StartedModule started = LeagueTestSupport.startModule(
                tempDir, LeagueRole.NODE, "node-1", "survival", backend);
        assertTrue(started.module.start());

        LeaguePointsResult result = started.module.getPointsService().submit(new LeaguePointsRequest(
                new LeagueClanRef("oneblock", 1L, "abc", "Alpha"),
                5, LeagueScope.MENSAL, "reason", "admin", "op-1")).toCompletableFuture().join();

        assertEquals(LeaguePointsStatus.REJECTED, result.getStatus());
        started.module.close();
    }
}

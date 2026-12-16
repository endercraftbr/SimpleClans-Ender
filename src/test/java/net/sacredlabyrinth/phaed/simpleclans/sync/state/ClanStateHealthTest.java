package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClanStateHealthTest {

    @Test
    void captureIncludesOperationalFields() {
        ClanStateRuntime runtime = new ClanStateRuntime(
                "survival",
                "srv-1",
                "2.20.0",
                1,
                false,
                new InMemoryStubRepository(),
                new InMemoryClanStateTransport("survival", "srv-1"),
                new net.sacredlabyrinth.phaed.simpleclans.state.BukkitClanStateProjection(
                        new net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager()),
                Runnable::run,
                java.util.concurrent.Executors.newSingleThreadExecutor(),
                java.time.Duration.ofSeconds(30));
        runtime.start();
        ClanStateHealth health = runtime.snapshotHealth();
        assertEquals(ClanStateRuntime.BootstrapPhase.ACTIVE, health.getPhase());
        assertEquals("srv-1", health.getServerId());
        assertEquals("survival", health.getGroupId());
        assertEquals("FULL", health.getRole());
        assertFalse(health.isDistributed());
        assertTrue(health.formatLines().stream().anyMatch(line -> line.startsWith("phase=")));
        runtime.stop();
    }
}

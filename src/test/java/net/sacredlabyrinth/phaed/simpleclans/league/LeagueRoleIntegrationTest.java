package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsRequest;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsResult;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LeagueRoleIntegrationTest {

    @TempDir
    Path tempDir;

    @Test
    public void coreAcceptsRegisteredForeignGroup() throws Exception {
        LeagueModuleHarness harness = LeagueModuleHarness.core(tempDir);
        LeaguePointsResult result = harness.apply(new LeaguePointsRequest(
                new LeagueClanRef("oneblock", 9L, "beta", "Beta"),
                4, LeagueScope.MENSAL, "event", "titans", "op-core-1"));

        assertEquals(LeaguePointsStatus.APPLIED, result.getStatus());
        harness.close();
    }

    @Test
    public void nodeAppliesFirstPointsForLocalClan() throws Exception {
        LeagueModuleHarness harness = LeagueModuleHarness.node(tempDir, "survival");
        LeaguePointsResult result = harness.apply(new LeaguePointsRequest(
                new LeagueClanRef("survival", 3L, "mine", "Mine"),
                7, LeagueScope.MENSAL, "first", "admin", "op-node-1"));

        assertEquals(LeaguePointsStatus.APPLIED, result.getStatus());
        harness.close();
    }

    @Test
    public void nodeRejectsForeignGroup() throws Exception {
        LeagueModuleHarness harness = LeagueModuleHarness.node(tempDir, "survival");
        LeaguePointsResult result = harness.apply(new LeaguePointsRequest(
                new LeagueClanRef("oneblock", 3L, "mine", "Mine"),
                7, LeagueScope.MENSAL, "first", "admin", "op-node-2"));

        assertEquals(LeaguePointsStatus.REJECTED, result.getStatus());
        harness.close();
    }

    @Test
    public void rankingKeepsSameTagInDifferentGroupsSeparate() {
        List<LeaguePointEntry> entries = Arrays.asList(
                entry("survival", 1L, "alpha", "Alpha Old", 10,
                        LocalDateTime.of(2026, 7, 1, 10, 0)),
                entry("oneblock", 2L, "alpha", "Alpha Other", 20,
                        LocalDateTime.of(2026, 7, 1, 9, 0))
        );

        List<LeagueStanding> standings = new LeagueRankingCalculator().rank(entries);

        assertEquals(2, standings.size());
        assertEquals("oneblock", standings.get(0).getClanGroupId());
        assertEquals("survival", standings.get(1).getClanGroupId());
    }

    @Test
    public void rankingUsesLatestSnapshotAfterRename() {
        List<LeaguePointEntry> entries = Arrays.asList(
                entry("survival", 5L, "old", "Old Name", 5,
                        LocalDateTime.of(2026, 7, 1, 8, 0)),
                entry("survival", 5L, "new", "New Name", 5,
                        LocalDateTime.of(2026, 7, 2, 8, 0))
        );

        LeagueStanding standing = new LeagueRankingCalculator().rank(entries).get(0);

        assertEquals("new", standing.getClanTag());
        assertEquals("New Name", standing.getClanNameSnapshot());
        assertEquals(10, standing.getPoints());
    }

    private LeaguePointEntry entry(String groupId, long clanId, String tag, String name, int delta,
                                   LocalDateTime createdAt) {
        LeagueClanRef clan = new LeagueClanRef(groupId, clanId, tag, name);
        return new LeaguePointEntry(0L, 1L, clan, groupId, delta, "reason",
                delta >= 0 ? LeagueOperation.ADD_MENSAL : LeagueOperation.REMOVE_MENSAL,
                createdAt, "admin", groupId, "op-" + clanId + "-" + createdAt);
    }

    private static final class LeagueModuleHarness {
        private final LeagueModule module;

        private LeagueModuleHarness(LeagueModule module) {
            this.module = module;
        }

        static LeagueModuleHarness core(Path tempDir) throws Exception {
            return bootstrap(tempDir, LeagueRole.CORE, null);
        }

        static LeagueModuleHarness node(Path tempDir, String groupId) throws Exception {
            return bootstrap(tempDir, LeagueRole.NODE, groupId);
        }

        private static LeagueModuleHarness bootstrap(Path tempDir, LeagueRole role, String groupId) throws Exception {
            LeagueTestSupport.SqliteMemoryBackend backend = new LeagueTestSupport.SqliteMemoryBackend();
            LeagueStorage storage = new LeagueStorage(backend);
            storage.createTables();
            LeagueTestSupport.seedMonthlyPeriod(storage);
            LeagueTestSupport.StartedModule started = LeagueTestSupport.startModule(
                    tempDir, role, role.name().toLowerCase() + "-1", groupId, backend);
            assertTrue(started.module.start());
            return new LeagueModuleHarness(started.module);
        }

        LeaguePointsResult apply(LeaguePointsRequest request) {
            return module.getPointsService().submit(request).toCompletableFuture().join();
        }

        void close() {
            module.close();
        }
    }
}

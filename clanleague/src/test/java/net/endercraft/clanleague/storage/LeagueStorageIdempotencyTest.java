package net.endercraft.clanleague.storage;

import net.endercraft.clanleague.api.LeagueClanRef;
import net.endercraft.clanleague.api.LeaguePointsRequest;
import net.endercraft.clanleague.api.LeaguePointsResult;
import net.endercraft.clanleague.api.LeaguePointsStatus;
import net.endercraft.clanleague.api.LeagueScope;
import net.endercraft.clanleague.domain.LeaguePeriod;
import net.endercraft.clanleague.domain.LeaguePeriodStatus;
import net.endercraft.clanleague.domain.LeaguePeriodType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LeagueStorageIdempotencyTest {

    private LeagueStorage storage;
    private LeaguePeriod monthly;
    private LeaguePeriod season;

    @BeforeEach
    public void setUp() throws SQLException {
        SqliteMemoryBackend backend = new SqliteMemoryBackend();
        storage = new LeagueStorage(backend);
        storage.createTables();
        assertTrue(storage.schemaReady());
        monthly = storage.insertPeriod(new LeaguePeriod(0L, LeaguePeriodType.MONTHLY, "monthly-2026-07",
                "July", LocalDateTime.of(2026, 7, 1, 0, 0), LocalDateTime.of(2026, 8, 1, 0, 0),
                LeaguePeriodStatus.ACTIVE, null, null, LocalDateTime.of(2026, 7, 1, 0, 0), "system"));
        season = storage.insertPeriod(new LeaguePeriod(0L, LeaguePeriodType.SEASON, "season-2026",
                "Season", LocalDateTime.of(2026, 1, 1, 0, 0), LocalDateTime.of(2026, 12, 31, 0, 0),
                LeaguePeriodStatus.ACTIVE, null, null, LocalDateTime.of(2026, 1, 1, 0, 0), "system"));
    }

    @Test
    public void schemaNotReadyBeforeCreateTables() throws SQLException {
        SqliteMemoryBackend backend = new SqliteMemoryBackend();
        LeagueStorage empty = new LeagueStorage(backend);
        assertFalse(empty.schemaReady());
    }

    @Test
    public void firstWriteReturnsApplied() throws SQLException {
        LeaguePointsResult result = apply(request(10, LeagueScope.MONTHLY, "op-1"), Collections.singletonList(monthly));

        assertEquals(LeaguePointsStatus.APPLIED, result.getStatus());
        assertEquals(1, result.getEntries().size());
    }

    @Test
    public void identicalRetryReturnsAlreadyApplied() throws SQLException {
        LeaguePointsRequest request = request(10, LeagueScope.MONTHLY, "op-1");
        storage.applyPointsTransaction(request, Collections.singletonList(monthly), "Survival", "node-1");
        LeaguePointsResult result = storage.applyPointsTransaction(request, Collections.singletonList(monthly),
                "Survival", "node-1");

        assertEquals(LeaguePointsStatus.ALREADY_APPLIED, result.getStatus());
        assertEquals(1, storage.findPointEntries(monthly.getId()).size());
    }

    @Test
    public void conflictingPayloadReturnsConflict() throws SQLException {
        LeaguePointsRequest original = request(10, LeagueScope.MONTHLY, "op-1");
        storage.applyPointsTransaction(original, Collections.singletonList(monthly), "Survival", "node-1");

        LeaguePointsRequest conflict = new LeaguePointsRequest(
                new LeagueClanRef("survival", 1L, "abc", "Alpha"),
                20, LeagueScope.MONTHLY, "reason", "admin", "op-1");

        LeaguePointsResult result = storage.applyPointsTransaction(conflict, Collections.singletonList(monthly),
                "Survival", "node-1");

        assertEquals(LeaguePointsStatus.CONFLICT, result.getStatus());
        assertEquals(10, storage.findPointEntries(monthly.getId()).get(0).getPointsDelta());
    }

    @Test
    public void bothScopesWriteTwoRowsAtomically() throws SQLException {
        LeaguePointsResult result = apply(request(15, LeagueScope.BOTH, "op-both"),
                Arrays.asList(monthly, season));

        assertEquals(LeaguePointsStatus.APPLIED, result.getStatus());
        assertEquals(2, result.getEntries().size());
        assertEquals(1, storage.findPointEntries(monthly.getId()).size());
        assertEquals(1, storage.findPointEntries(season.getId()).size());
    }

    @Test
    public void concurrentWritesKeepSingleRowPerPeriod() throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        LeaguePointsRequest request = request(8, LeagueScope.MONTHLY, "op-concurrent");

        Future<LeaguePointsResult> first = executor.submit(callable(request, ready, start));
        Future<LeaguePointsResult> second = executor.submit(callable(request, ready, start));
        start.countDown();

        LeaguePointsStatus firstStatus = first.get(5, TimeUnit.SECONDS).getStatus();
        LeaguePointsStatus secondStatus = second.get(5, TimeUnit.SECONDS).getStatus();
        executor.shutdownNow();

        assertTrue(firstStatus == LeaguePointsStatus.APPLIED || firstStatus == LeaguePointsStatus.ALREADY_APPLIED);
        assertTrue(secondStatus == LeaguePointsStatus.APPLIED || secondStatus == LeaguePointsStatus.ALREADY_APPLIED);
        assertEquals(1, storage.findPointEntries(monthly.getId()).size());
    }

    private java.util.concurrent.Callable<LeaguePointsResult> callable(LeaguePointsRequest request,
                                                                       CountDownLatch ready,
                                                                       CountDownLatch start) {
        return new java.util.concurrent.Callable<LeaguePointsResult>() {
            @Override
            public LeaguePointsResult call() throws Exception {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                return storage.applyPointsTransaction(request, Collections.singletonList(monthly),
                        "Survival", "node-1");
            }
        };
    }

    private LeaguePointsResult apply(LeaguePointsRequest request, List<LeaguePeriod> periods) throws SQLException {
        return storage.applyPoints(request, "Survival", periods, "node-1");
    }

    private LeaguePointsRequest request(int delta, LeagueScope scope, String operationKey) {
        return new LeaguePointsRequest(
                new LeagueClanRef("survival", 1L, "abc", "Alpha"),
                delta, scope, "event", "titansbattle", operationKey);
    }

    private static final class SqliteMemoryBackend implements LeagueStorage.Backend {
        private final Connection connection;

        private SqliteMemoryBackend() throws SQLException {
            connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        }

        @Override
        public Connection openConnection() {
            return connection;
        }

        @Override
        public String getTableName(String name) {
            return "cl_" + name;
        }

        @Override
        public boolean isUsingMysql() {
            return false;
        }

        @Override
        public boolean closesConnections() {
            return false;
        }
    }
}

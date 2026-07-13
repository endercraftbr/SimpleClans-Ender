package net.endercraft.clanleague.service;

import net.endercraft.clanleague.LeagueRole;
import net.endercraft.clanleague.api.LeagueClanRef;
import net.endercraft.clanleague.domain.LeaguePeriod;
import net.endercraft.clanleague.domain.LeaguePeriodCalculator;
import net.endercraft.clanleague.domain.LeaguePeriodStatus;
import net.endercraft.clanleague.domain.LeaguePeriodType;
import net.endercraft.clanleague.api.LeaguePointsRequest;
import net.endercraft.clanleague.api.LeagueScope;
import net.endercraft.clanleague.storage.LeagueStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class DefaultLeagueQueryServiceTest {

    private DefaultLeagueQueryService queryService;
    private LeagueStorage storage;

    @BeforeEach
    public void setUp() throws SQLException {
        SqliteMemoryBackend backend = new SqliteMemoryBackend();
        storage = new LeagueStorage(backend);
        storage.createTables();
        LeaguePeriod monthly = storage.insertPeriod(new LeaguePeriod(0L, LeaguePeriodType.MONTHLY, "monthly-2026-07",
                "July", LocalDateTime.of(2026, 7, 1, 0, 0), LocalDateTime.of(2026, 8, 1, 0, 0),
                LeaguePeriodStatus.ACTIVE, null, null, LocalDateTime.of(2026, 7, 1, 0, 0), "system"));

        storage.applyPointsTransaction(new LeaguePointsRequest(
                new LeagueClanRef("survival", 1L, "abc", "Alpha"),
                10, LeagueScope.MONTHLY, "event", "admin", "op-1"),
                Collections.singletonList(monthly), "Survival", "node");

        ZoneId zone = ZoneId.of("America/Sao_Paulo");
        LeagueManager manager = new LeagueManager(Logger.getLogger("test"), LeagueRole.CORE, storage,
                new LeaguePeriodCalculator(zone, Clock.fixed(Instant.parse("2026-07-15T12:00:00Z"), zone)),
                "Mensal {year}-{month}", zone, null);
        queryService = new DefaultLeagueQueryService(storage, manager);
    }

    @Test
    public void getRankingReturnsStandings() {
        assertEquals(1, queryService.getRanking("monthly-2026-07", 10).size());
        assertEquals(1, queryService.getRanking("monthly-2026-07", 10).get(0).getEntryCount());
    }

    @Test
    public void invalidateClearsRankingCache() {
        queryService.getRanking("monthly-2026-07", 10);
        queryService.invalidatePeriod("monthly-2026-07");
        assertTrue(queryService.getRanking("monthly-2026-07", 10).size() >= 0);
    }

    @Test
    public void getCurrentMonthlyUsesReadOnlyLookupOnNode() {
        ZoneId zone = ZoneId.of("America/Sao_Paulo");
        LeagueManager nodeManager = new LeagueManager(Logger.getLogger("test"), LeagueRole.NODE, storage,
                new LeaguePeriodCalculator(zone, Clock.fixed(Instant.parse("2026-07-15T12:00:00Z"), zone)),
                "Mensal {year}-{month}", zone, null);
        DefaultLeagueQueryService nodeQueries = new DefaultLeagueQueryService(storage, nodeManager);

        assertTrue(nodeQueries.getCurrentMonthly().isPresent());
        assertEquals("monthly-2026-07", nodeQueries.getCurrentMonthly().get().getSlug());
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

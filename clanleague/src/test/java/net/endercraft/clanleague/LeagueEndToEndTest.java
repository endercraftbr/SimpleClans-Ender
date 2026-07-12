package net.endercraft.clanleague;

import net.endercraft.clanleague.api.LeagueClanRef;
import net.endercraft.clanleague.api.LeagueGroupRegistry;
import net.endercraft.clanleague.api.LeaguePointsRequest;
import net.endercraft.clanleague.api.LeaguePointsResult;
import net.endercraft.clanleague.api.LeaguePointsStatus;
import net.endercraft.clanleague.api.LeagueScope;
import net.endercraft.clanleague.api.LeagueStandingView;
import net.endercraft.clanleague.domain.LeaguePeriod;
import net.endercraft.clanleague.domain.LeaguePeriodCalculator;
import net.endercraft.clanleague.domain.LeaguePeriodStatus;
import net.endercraft.clanleague.domain.LeaguePeriodType;
import net.endercraft.clanleague.service.DefaultLeaguePointsService;
import net.endercraft.clanleague.service.DefaultLeagueQueryService;
import net.endercraft.clanleague.service.LeagueManager;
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
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LeagueEndToEndTest {

    private LeagueStorage storage;
    private DefaultLeaguePointsService pointsService;
    private DefaultLeagueQueryService queryService;
    private LeagueManager manager;
    private LeaguePeriod season;

    @BeforeEach
    public void setUp() throws SQLException {
        SqliteMemoryBackend backend = new SqliteMemoryBackend();
        storage = new LeagueStorage(backend);
        storage.createTables();

        ZoneId zone = ZoneId.of("America/Sao_Paulo");
        Clock clock = Clock.fixed(Instant.parse("2026-07-15T12:00:00Z"), zone);
        LeaguePeriodCalculator calculator = new LeaguePeriodCalculator(zone, clock);
        manager = new LeagueManager(Logger.getLogger("LeagueEndToEndTest"), LeagueRole.CORE, storage,
                calculator, "Mensal {year}-{month}", zone, null);

        season = storage.insertPeriod(new LeaguePeriod(0L, LeaguePeriodType.SEASON, "season-2026",
                "Season", LocalDateTime.of(2026, 1, 1, 0, 0), LocalDateTime.of(2026, 12, 31, 0, 0),
                LeaguePeriodStatus.ACTIVE, null, null, LocalDateTime.of(2026, 1, 1, 0, 0), "system"));

        LeagueGroupRegistry registry = new LeagueGroupRegistry() {
            @Override
            public Optional<String> findDisplayName(String groupId) {
                return "survival".equals(groupId) ? Optional.of("Survival") : Optional.empty();
            }

            @Override
            public java.util.Map<String, String> getGroups() {
                return Collections.singletonMap("survival", "Survival");
            }
        };

        DefaultLeaguePointsService.MonthlyPeriodEnsurer ensurer =
                new DefaultLeaguePointsService.MonthlyPeriodEnsurer() {
                    @Override
                    public LeaguePeriod ensureCurrentMonthlyPeriod() {
                        return manager.ensureCurrentMonthlyPeriod();
                    }
                };

        pointsService = new DefaultLeaguePointsService(Logger.getLogger("LeagueEndToEndTest"),
                Executors.newSingleThreadExecutor(), storage, registry, LeagueRole.CORE, "",
                "core-1", zone, ensurer, null);
        queryService = new DefaultLeagueQueryService(storage, manager);
    }

    @Test
    public void coreEnsuresMonthlyAppliesBothScopesAndHonorsIdempotency() {
        LeaguePeriod monthly = manager.ensureCurrentMonthlyPeriod();
        assertTrue(monthly.getId() > 0);

        LeagueClanRef clan = new LeagueClanRef("survival", 42L, "mine", "Mine Clan");
        LeaguePointsRequest request = new LeaguePointsRequest(clan, 15, LeagueScope.BOTH,
                "event win", "admin", "op-e2e-1");

        LeaguePointsResult first = pointsService.apply(request);
        assertEquals(LeaguePointsStatus.APPLIED, first.getStatus());
        assertEquals(2, first.getEntries().size());

        List<LeagueStandingView> monthlyRanking = queryService.getRanking(monthly.getSlug(), 10);
        assertEquals(1, monthlyRanking.size());
        assertEquals(15, monthlyRanking.get(0).getPoints());
        assertEquals(42L, monthlyRanking.get(0).getClanId());

        List<LeagueStandingView> seasonRanking = queryService.getRanking(season.getSlug(), 10);
        assertEquals(1, seasonRanking.size());
        assertEquals(15, seasonRanking.get(0).getPoints());

        LeaguePointsResult second = pointsService.apply(request);
        assertEquals(LeaguePointsStatus.ALREADY_APPLIED, second.getStatus());
        assertEquals(2, second.getEntries().size());
        assertEquals(1, queryService.getRanking(monthly.getSlug(), 10).size());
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

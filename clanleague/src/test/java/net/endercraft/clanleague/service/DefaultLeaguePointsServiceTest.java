package net.endercraft.clanleague.service;

import net.endercraft.clanleague.LeagueRole;
import net.endercraft.clanleague.api.LeagueClanRef;
import net.endercraft.clanleague.api.LeagueGroupRegistry;
import net.endercraft.clanleague.api.LeaguePointsRequest;
import net.endercraft.clanleague.api.LeaguePointsResult;
import net.endercraft.clanleague.api.LeaguePointsStatus;
import net.endercraft.clanleague.api.LeagueScope;
import net.endercraft.clanleague.domain.LeaguePeriod;
import net.endercraft.clanleague.domain.LeaguePeriodStatus;
import net.endercraft.clanleague.domain.LeaguePeriodType;
import net.endercraft.clanleague.storage.LeagueStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class DefaultLeaguePointsServiceTest {

    private LeagueStorage storage;
    private DefaultLeaguePointsService nodeService;
    private DefaultLeaguePointsService coreService;
    private LeaguePeriod season;
    private final CopyOnWriteArrayList<DefaultLeaguePointsService.LeaguePointsUpdate> updates =
            new CopyOnWriteArrayList<>();

    @BeforeEach
    public void setUp() throws SQLException {
        SqliteMemoryBackend backend = new SqliteMemoryBackend();
        storage = new LeagueStorage(backend);
        storage.createTables();
        storage.insertPeriod(new LeaguePeriod(0L, LeaguePeriodType.MONTHLY, "monthly-2026-07",
                "July", LocalDateTime.of(2026, 7, 1, 0, 0), LocalDateTime.of(2026, 8, 1, 0, 0),
                LeaguePeriodStatus.ACTIVE, null, null, LocalDateTime.of(2026, 7, 1, 0, 0), "system"));
        season = storage.insertPeriod(new LeaguePeriod(0L, LeaguePeriodType.SEASON, "season-2026",
                "Season", LocalDateTime.of(2026, 1, 1, 0, 0), LocalDateTime.of(2026, 12, 31, 0, 0),
                LeaguePeriodStatus.ACTIVE, null, null, LocalDateTime.of(2026, 1, 1, 0, 0), "system"));

        LeagueGroupRegistry registry = new LeagueGroupRegistry() {
            @Override
            public Optional<String> findDisplayName(String groupId) {
                if ("survival".equals(groupId)) {
                    return Optional.of("Survival");
                }
                if ("oneblock".equals(groupId)) {
                    return Optional.of("OneBlock");
                }
                return Optional.empty();
            }

            @Override
            public java.util.Map<String, String> getGroups() {
                java.util.Map<String, String> groups = new java.util.LinkedHashMap<>();
                groups.put("survival", "Survival");
                groups.put("oneblock", "OneBlock");
                return groups;
            }
        };

        DefaultLeaguePointsService.MonthlyPeriodEnsurer ensurer =
                new DefaultLeaguePointsService.MonthlyPeriodEnsurer() {
                    @Override
                    public LeaguePeriod ensureCurrentMonthlyPeriod() {
                        return storage.findPeriodBySlug("monthly-2026-07");
                    }
                };

        java.util.function.Consumer<DefaultLeaguePointsService.LeaguePointsUpdate> publisher =
                new java.util.function.Consumer<DefaultLeaguePointsService.LeaguePointsUpdate>() {
                    @Override
                    public void accept(DefaultLeaguePointsService.LeaguePointsUpdate update) {
                        updates.add(update);
                    }
                };

        nodeService = new DefaultLeaguePointsService(Logger.getLogger("test"), Executors.newSingleThreadExecutor(),
                storage, registry, LeagueRole.NODE, "survival", "node-1",
                ZoneId.of("America/Sao_Paulo"), ensurer, publisher);

        coreService = new DefaultLeaguePointsService(Logger.getLogger("test"), Executors.newSingleThreadExecutor(),
                storage, registry, LeagueRole.CORE, "", "core-1",
                ZoneId.of("America/Sao_Paulo"), ensurer, publisher);
    }

    @Test
    public void nodeRejectsForeignGroup() {
        LeaguePointsResult result = nodeService.apply(new LeaguePointsRequest(
                new LeagueClanRef("oneblock", 1L, "abc", "Alpha"),
                5, LeagueScope.MONTHLY, "reason", "admin", "op-foreign"));

        assertEquals(LeaguePointsStatus.REJECTED, result.getStatus());
        assertEquals("league.group.forbidden", result.getMessageKey());
    }

    @Test
    public void coreAcceptsAnyRegisteredGroup() {
        LeaguePointsResult result = coreService.apply(new LeaguePointsRequest(
                new LeagueClanRef("oneblock", 3L, "xyz", "Beta"),
                5, LeagueScope.MONTHLY, "reason", "admin", "op-core"));

        assertEquals(LeaguePointsStatus.APPLIED, result.getStatus());
    }

    @Test
    public void bothScopeWritesTwoPeriods() {
        LeaguePointsResult result = coreService.apply(new LeaguePointsRequest(
                new LeagueClanRef("survival", 2L, "abc", "Alpha"),
                5, LeagueScope.BOTH, "reason", "admin", "op-both"));

        assertEquals(LeaguePointsStatus.APPLIED, result.getStatus());
        assertEquals(2, result.getEntries().size());
        assertEquals(1, storage.findPointEntries(storage.findPeriodBySlug("monthly-2026-07").getId()).size());
        assertEquals(1, storage.findPointEntries(season.getId()).size());
        assertEquals(2, updates.size());
    }

    @Test
    public void bothScopeAppliesOnlyToExistingPeriods() throws SQLException {
        storage.updatePeriodStatus(season.getId(), LeaguePeriodStatus.CLOSED,
                LocalDateTime.of(2026, 7, 12, 0, 0), "admin");

        LeaguePointsResult result = coreService.apply(new LeaguePointsRequest(
                new LeagueClanRef("survival", 4L, "abc", "Alpha"),
                5, LeagueScope.BOTH, "reason", "admin", "op-both-partial"));

        assertEquals(LeaguePointsStatus.APPLIED, result.getStatus());
        assertEquals(1, result.getEntries().size());
        assertEquals(1, storage.findPointEntries(storage.findPeriodBySlug("monthly-2026-07").getId()).size());
        assertEquals(0, storage.findPointEntries(season.getId()).size());
    }

    @Test
    public void bothScopeAppliesOnlyWhenSeasonExists() throws SQLException {
        storage.updatePeriodStatus(storage.findPeriodBySlug("monthly-2026-07").getId(),
                LeaguePeriodStatus.CLOSED, LocalDateTime.of(2026, 7, 12, 0, 0), "admin");

        LeaguePointsResult result = nodeService.apply(new LeaguePointsRequest(
                new LeagueClanRef("survival", 6L, "abc", "Alpha"),
                5, LeagueScope.BOTH, "reason", "admin", "op-both-season-only"));

        assertEquals(LeaguePointsStatus.APPLIED, result.getStatus());
        assertEquals(1, result.getEntries().size());
        assertEquals(0, storage.findPointEntries(storage.findPeriodBySlug("monthly-2026-07").getId()).size());
        assertEquals(1, storage.findPointEntries(season.getId()).size());
    }

    @Test
    public void missingPeriodsAreIgnored() throws SQLException {
        storage.updatePeriodStatus(season.getId(), LeaguePeriodStatus.CLOSED,
                LocalDateTime.of(2026, 7, 12, 0, 0), "admin");

        LeaguePointsResult result = nodeService.apply(new LeaguePointsRequest(
                new LeagueClanRef("survival", 5L, "abc", "Alpha"),
                5, LeagueScope.SEASON, "reason", "admin", "op-missing-season"));

        assertEquals(LeaguePointsStatus.APPLIED, result.getStatus());
        assertEquals(0, result.getEntries().size());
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

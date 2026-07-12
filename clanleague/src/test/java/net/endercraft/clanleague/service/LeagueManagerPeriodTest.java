package net.endercraft.clanleague.service;

import net.endercraft.clanleague.LeagueRole;
import net.endercraft.clanleague.domain.LeagueException;
import net.endercraft.clanleague.domain.LeaguePeriod;
import net.endercraft.clanleague.domain.LeaguePeriodCalculator;
import net.endercraft.clanleague.domain.LeaguePeriodStatus;
import net.endercraft.clanleague.domain.LeaguePeriodType;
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
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class LeagueManagerPeriodTest {

    private LeagueStorage storage;
    private LeagueManager manager;
    private final List<String> published = new ArrayList<>();

    @BeforeEach
    public void setUp() throws SQLException {
        SqliteMemoryBackend backend = new SqliteMemoryBackend();
        storage = new LeagueStorage(backend);
        storage.createTables();

        ZoneId zone = ZoneId.of("America/Sao_Paulo");
        Clock clock = Clock.fixed(Instant.parse("2026-07-15T12:00:00Z"), zone);
        LeaguePeriodCalculator calculator = new LeaguePeriodCalculator(zone, clock);

        manager = new LeagueManager(Logger.getLogger("LeagueManagerPeriodTest"), LeagueRole.CORE,
                storage, calculator, "Mensal {year}-{month}", zone, new java.util.function.Consumer<String>() {
                    @Override
                    public void accept(String slug) {
                        published.add(slug);
                    }
                });
    }

    @Test
    public void ensureCurrentMonthlyPeriodCreatesOnce() {
        LeaguePeriod first = manager.ensureCurrentMonthlyPeriod();
        LeaguePeriod second = manager.ensureCurrentMonthlyPeriod();

        assertEquals("monthly-2026-07", first.getSlug());
        assertEquals(first.getId(), second.getId());
        assertEquals(1, published.size());
    }

    @Test
    public void createSeasonRejectsOverlap() throws LeagueException {
        manager.createSeason("season-a", LocalDateTime.of(2026, 1, 1, 0, 0),
                LocalDateTime.of(2026, 6, 1, 0, 0), "Season A", "admin");

        assertThrows(LeagueException.class, new org.junit.jupiter.api.function.Executable() {
            @Override
            public void execute() throws LeagueException {
                manager.createSeason("season-b", LocalDateTime.of(2026, 5, 1, 0, 0),
                        LocalDateTime.of(2026, 8, 1, 0, 0), "Season B", "admin");
            }
        });
    }

    @Test
    public void promoteScheduledSeasonsActivatesAndClosesExpired() throws LeagueException {
        storage.insertPeriod(new LeaguePeriod(0L, LeaguePeriodType.SEASON, "future",
                "Future", LocalDateTime.of(2026, 8, 1, 0, 0), LocalDateTime.of(2026, 9, 1, 0, 0),
                LeaguePeriodStatus.SCHEDULED, null, null, LocalDateTime.of(2026, 7, 1, 0, 0), "admin"));
        LeaguePeriod scheduled = storage.insertPeriod(new LeaguePeriod(0L, LeaguePeriodType.SEASON, "starts-now",
                "Starts", LocalDateTime.of(2026, 7, 1, 0, 0), LocalDateTime.of(2026, 8, 1, 0, 0),
                LeaguePeriodStatus.SCHEDULED, null, null, LocalDateTime.of(2026, 7, 1, 0, 0), "admin"));
        storage.insertPeriod(new LeaguePeriod(0L, LeaguePeriodType.MONTHLY, "monthly-2026-06",
                "June", LocalDateTime.of(2026, 6, 1, 0, 0), LocalDateTime.of(2026, 7, 1, 0, 0),
                LeaguePeriodStatus.ACTIVE, null, null, LocalDateTime.of(2026, 6, 1, 0, 0), "system"));

        manager.promoteScheduledSeasons();

        assertEquals(LeaguePeriodStatus.ACTIVE, storage.findPeriodBySlug("starts-now").getStatus());
        assertEquals(LeaguePeriodStatus.SCHEDULED, storage.findPeriodBySlug("future").getStatus());
        assertEquals(LeaguePeriodStatus.CLOSED, storage.findPeriodBySlug("monthly-2026-06").getStatus());
        assertNotNull(scheduled);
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

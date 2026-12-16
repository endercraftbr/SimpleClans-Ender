package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueGroupRegistry;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsRequest;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsResult;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsStatus;
import net.sacredlabyrinth.phaed.simpleclans.managers.LeagueSettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SyncSettingsManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class DefaultLeaguePointsServiceTest {

    private LeagueStorage storage;
    private DefaultLeaguePointsService service;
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

        SimpleClans plugin = mock(SimpleClans.class);
        LeagueSettingsManager leagueSettings = mock(LeagueSettingsManager.class);
        SyncSettingsManager syncSettings = mock(SyncSettingsManager.class);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("DefaultLeaguePointsServiceTest"));
        when(plugin.getLeagueSettingsManager()).thenReturn(leagueSettings);
        when(plugin.getSyncSettingsManager()).thenReturn(syncSettings);
        when(leagueSettings.getTimeZone()).thenReturn("America/Sao_Paulo");
        when(syncSettings.getLeagueRole()).thenReturn(LeagueRole.NODE);
        when(syncSettings.getGroupId()).thenReturn("survival");
        when(syncSettings.getServerId()).thenReturn("node-1");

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

        service = new DefaultLeaguePointsService(plugin, storage, Executors.newSingleThreadExecutor(),
                registry, new DefaultLeaguePointsService.MonthlyPeriodEnsurer() {
                    @Override
                    public LeaguePeriod ensureCurrentMonthlyPeriod() {
                        return storage.findPeriodBySlug("monthly-2026-07");
                    }
                }, new java.util.function.Consumer<DefaultLeaguePointsService.LeaguePointsUpdate>() {
                    @Override
                    public void accept(DefaultLeaguePointsService.LeaguePointsUpdate update) {
                        updates.add(update);
                    }
                });
    }

    @Test
    public void nodeRejectsForeignGroup() {
        LeaguePointsRequest request = new LeaguePointsRequest(
                new LeagueClanRef("oneblock", 1L, "abc", "Alpha"),
                5, LeagueScope.MENSAL, "reason", "admin", "op-foreign");

        LeaguePointsResult result = service.apply(request);

        assertEquals(LeaguePointsStatus.REJECTED, result.getStatus());
        assertEquals("league.group.rejected", result.getMessageKey());
    }

    @Test
    public void appliesPointsForOwnGroup() {
        LeaguePointsRequest request = new LeaguePointsRequest(
                new LeagueClanRef("survival", 2L, "abc", "Alpha"),
                5, LeagueScope.MENSAL, "reason", "admin", "op-own");

        LeaguePointsResult result = service.apply(request);

        assertEquals(LeaguePointsStatus.APPLIED, result.getStatus());
        assertEquals(1, updates.size());
        assertEquals("survival", updates.get(0).getGroupId());
        assertEquals(2L, updates.get(0).getClanId());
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
            return "sc_" + name;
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

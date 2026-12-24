package net.sacredlabyrinth.phaed.simpleclans.managers;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.proxy.ProxyManager;
import net.sacredlabyrinth.phaed.simpleclans.storage.DBCore;
import org.bukkit.Bukkit;
import org.bukkit.plugin.PluginManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;
import java.util.logging.Logger;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Player rows must not keep a tag or leadership of a clan that no longer exists.
 * Runs the real queries against an in-memory SQLite database.
 */
class StorageManagerOrphanedPlayersTest {

    private static final long DAY = 86_400_000L;
    private final long now = System.currentTimeMillis();

    private StorageManager storageManager;
    private Connection connection;
    private MockedStatic<SimpleClans> simpleClansStatic;
    private MockedStatic<Bukkit> bukkitStatic;

    @BeforeEach
    void setUp() throws Exception {
        SimpleClans plugin = mock(SimpleClans.class);
        SettingsManager settings = mock(SettingsManager.class);
        ClanManager clanManager = mock(ClanManager.class);
        ProxyManager proxyManager = mock(ProxyManager.class);
        when(plugin.getSettingsManager()).thenReturn(settings);
        when(plugin.getClanManager()).thenReturn(clanManager);
        when(plugin.getProxyManager()).thenReturn(proxyManager);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("StorageManagerOrphanedPlayersTest"));
        when(settings.getString(MYSQL_TABLE_PREFIX)).thenReturn("sc_");
        when(settings.getInt(PURGE_INACTIVE_CLAN_DAYS)).thenReturn(30);
        when(settings.getInt(PURGE_UNVERIFIED_CLAN_DAYS)).thenReturn(30);
        simpleClansStatic = Mockito.mockStatic(SimpleClans.class,
                call -> call.getMethod().getReturnType() == String.class ? "{0}" : null);
        simpleClansStatic.when(SimpleClans::getInstance).thenReturn(plugin);
        bukkitStatic = Mockito.mockStatic(Bukkit.class);
        bukkitStatic.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));

        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        DBCore core = mock(DBCore.class);
        when(core.getConnection()).thenReturn(connection);
        when(core.select(anyString())).thenAnswer(call -> connection.createStatement().executeQuery(call.getArgument(0)));
        Mockito.doAnswer(call -> {
            sql(call.getArgument(0));
            return null;
        }).when(core).executeUpdate(anyString());

        storageManager = new StorageManager(plugin);
        Field field = StorageManager.class.getDeclaredField("core");
        field.setAccessible(true);
        field.set(storageManager, core);

        sql("CREATE TABLE sc_clans (id INTEGER PRIMARY KEY, verified INT, friendly_fire INT, tag TEXT, color_tag TEXT, " +
                "name TEXT, description TEXT, packed_allies TEXT, packed_rivals TEXT, packed_bb TEXT, flags TEXT, " +
                "ranks TEXT, founded BIGINT, last_used BIGINT, balance DOUBLE, fee_value DOUBLE, fee_enabled INT, banner TEXT)");
        sql("CREATE TABLE sc_players (uuid TEXT, name TEXT, tag TEXT, leader INT, friendly_fire INT, trusted INT, " +
                "neutral_kills INT, rival_kills INT, civilian_kills INT, ally_kills INT, deaths INT, last_seen BIGINT, " +
                "join_date BIGINT, flags TEXT, packed_past_clans TEXT, resign_times TEXT, locale TEXT)");
    }

    @AfterEach
    void tearDown() throws SQLException {
        connection.close();
        bukkitStatic.close();
        simpleClansStatic.close();
    }

    @Test
    void purgedClanLeavesNoTagOrLeadershipBehind() throws SQLException {
        clan("old", now - 200 * DAY, now - 40 * DAY);
        clan("live", now - 200 * DAY, now);
        player("abandoned", "old", 1, now - DAY);
        player("member", "live", 1, now - DAY);

        storageManager.importFromDatabase();

        assertRow("abandoned", "", 0, 0);
        assertRow("member", "live", 1, 1);
    }

    @Test
    void existingOrphanedRecordsAreUnlinked() throws SQLException {
        clan("live", now - 200 * DAY, now);
        player("tagless_clan", "gone", 1, now - DAY);
        player("leader_without_tag", "", 1, now - DAY);
        player("member", "live", 0, now - DAY);

        storageManager.importFromDatabase();

        assertRow("tagless_clan", "", 0, 0);
        assertRow("leader_without_tag", "", 0, 0);
        assertRow("member", "live", 0, 1);
    }

    @Test
    void leaderOfAnOlderClanWithTheSameTagIsNotInherited() throws SQLException {
        clan("nexo", now - 5 * DAY, now);
        player("inherited", "nexo", 1, now - 60 * DAY);
        player("founder", "nexo", 1, now - DAY);
        player("never_seen_value", "nexo", 0, 0);

        storageManager.importFromDatabase();

        assertRow("inherited", "", 0, 0);
        assertRow("founder", "nexo", 1, 1);
        assertRow("never_seen_value", "nexo", 0, 1);
    }

    @Test
    void anEmptyClanTableNeverWipesMemberships() throws SQLException {
        player("member", "live", 1, now - DAY);

        storageManager.importFromDatabase();

        assertRow("member", "live", 1, 1);
    }

    @Test
    void aNewClanDoesNotTakeTheRecordsLeftUnderItsTag() throws SQLException {
        clan("live", now - 200 * DAY, now);
        player("leftover", "nexo", 1, now - 60 * DAY);
        player("member", "live", 1, now - DAY);

        storageManager.unlinkPlayersFromMissingClan("nexo");
        storageManager.unlinkPlayersFromMissingClan("live");

        assertRow("leftover", "", 0, 0);
        assertRow("member", "live", 1, 1);
    }

    private void sql(String query) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(query);
        }
    }

    private void clan(String tag, long founded, long lastUsed) throws SQLException {
        sql("INSERT INTO sc_clans (verified, friendly_fire, tag, color_tag, name, description, packed_allies, packed_rivals, " +
                "packed_bb, flags, ranks, founded, last_used, balance, fee_value, fee_enabled) " +
                "VALUES (1, 0, '" + tag + "', '" + tag + "', '" + tag + "', '', '', '', '', '', '', " + founded + ", " +
                lastUsed + ", 0, 0, 0)");
    }

    private void player(String name, String tag, int leader, long lastSeen) throws SQLException {
        sql("INSERT INTO sc_players VALUES ('" + UUID.randomUUID() + "', '" + name + "', '" + tag + "', " + leader +
                ", 0, 1, 0, 0, 0, 0, 0, " + lastSeen + ", 0, '', '', '', '')");
    }

    private void assertRow(String name, String tag, int leader, int trusted) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet row = statement.executeQuery("SELECT tag, leader, trusted FROM sc_players WHERE name = '" + name + "'")) {
            row.next();
            assertEquals(tag + "/" + leader + "/" + trusted,
                    row.getString("tag") + "/" + row.getInt("leader") + "/" + row.getInt("trusted"), name);
        }
    }
}

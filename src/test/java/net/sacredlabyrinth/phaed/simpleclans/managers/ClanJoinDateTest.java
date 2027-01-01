package net.sacredlabyrinth.phaed.simpleclans.managers;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayerDuplicates;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.proxy.ProxyManager;
import net.sacredlabyrinth.phaed.simpleclans.storage.DBCore;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.entity.Player;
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
import java.util.Arrays;
import java.util.UUID;
import java.util.logging.Logger;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.MYSQL_TABLE_PREFIX;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.PERFORMANCE_SAVE_PERIODICALLY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The join date is what the tournament rule trusts: it has to be saved, and only a real clan switch may renew it.
 */
class ClanJoinDateTest {

    private static final long OLD = 1_000_000L;

    private SimpleClans plugin;
    private SettingsManager settings;
    private ClanManager clanManager;
    private StorageManager storageManager;
    private Connection connection;
    private MockedStatic<SimpleClans> simpleClansStatic;
    private MockedStatic<Bukkit> bukkitStatic;

    @BeforeEach
    void setUp() throws Exception {
        plugin = mock(SimpleClans.class);
        settings = mock(SettingsManager.class);
        Server server = mock(Server.class);
        when(plugin.getSettingsManager()).thenReturn(settings);
        when(plugin.getProxyManager()).thenReturn(mock(ProxyManager.class));
        when(plugin.getPermissionsManager()).thenReturn(mock(PermissionsManager.class));
        when(plugin.getServer()).thenReturn(server);
        when(server.getOfflinePlayer(Mockito.any(UUID.class)))
                .thenReturn(mock(org.bukkit.OfflinePlayer.class));
        when(plugin.getLogger()).thenReturn(Logger.getLogger("ClanJoinDateTest"));
        when(settings.getString(MYSQL_TABLE_PREFIX)).thenReturn("sc_");
        simpleClansStatic = Mockito.mockStatic(SimpleClans.class,
                call -> call.getMethod().getReturnType() == String.class ? "{0}" : null);
        simpleClansStatic.when(SimpleClans::getInstance).thenReturn(plugin);
        bukkitStatic = Mockito.mockStatic(Bukkit.class);
        bukkitStatic.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));

        connection = DriverManager.getConnection("jdbc:sqlite::memory:");
        DBCore core = mock(DBCore.class);
        when(core.getConnection()).thenReturn(connection);

        storageManager = new StorageManager(plugin);
        Field field = StorageManager.class.getDeclaredField("core");
        field.setAccessible(true);
        field.set(storageManager, core);
        clanManager = new ClanManager();
        when(plugin.getClanManager()).thenReturn(clanManager);
        when(plugin.getStorageManager()).thenReturn(storageManager);

        sql("CREATE TABLE sc_clans (verified INT, friendly_fire INT, tag TEXT, color_tag TEXT, name TEXT, " +
                "description TEXT, packed_allies TEXT, packed_rivals TEXT, packed_bb TEXT, flags TEXT, ranks TEXT, " +
                "founded BIGINT, last_used BIGINT, balance DOUBLE, fee_value DOUBLE, fee_enabled INT, banner TEXT)");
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
    void switchingClansSavesTheNewJoinDate() throws SQLException {
        Clan nox = clan("nox");
        Clan gld = clan("gld");
        ClanPlayer member = row(UUID.randomUUID(), "Steve", nox, OLD);
        long before = System.currentTimeMillis();

        gld.addPlayerToClan(member);

        assertTrue(member.getJoinDate() >= before);
        assertEquals(member.getJoinDate(), savedJoinDate(member.getUniqueId()));
    }

    @Test
    void periodicSaveIncludesTheJoinDate() throws SQLException {
        when(settings.is(PERFORMANCE_SAVE_PERIODICALLY)).thenReturn(true);
        ClanPlayer member = row(UUID.randomUUID(), "Steve", clan("nox"), 0);
        member.setJoinDate(OLD);

        storageManager.updateClanPlayer(member);
        storageManager.saveModified();

        assertEquals(OLD, savedJoinDate(member.getUniqueId()));
    }

    @Test
    void addingAMemberAgainKeepsTheJoinDate() throws SQLException {
        Clan nox = clan("nox");
        ClanPlayer member = row(UUID.randomUUID(), "Steve", nox, OLD);

        nox.addPlayerToClan(member);

        assertEquals(OLD, member.getJoinDate());
    }

    @Test
    void newUuidOfTheSamePlayerKeepsTheJoinDate() throws SQLException {
        Clan nox = clan("nox");
        ClanPlayer offline = row(ClanPlayerDuplicates.offlineUuid("Steve"), "Steve", nox, OLD);
        nox.importMember(offline);
        UUID online = UUID.randomUUID();
        // The new row does not exist yet and inserts are not under test, so create it up front
        sql("INSERT INTO sc_players (uuid, name, tag, join_date) VALUES ('" + online + "', 'Steve', '', 0)");
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(online);
        when(player.getName()).thenReturn("Steve");

        ClanPlayer adopted = clanManager.adoptOnlineIdentity(player);

        assertEquals(nox, adopted.getClan());
        assertEquals(OLD, adopted.getJoinDate());
        assertEquals(OLD, savedJoinDate(online));
    }

    @Test
    void duplicateFromAnotherClanDoesNotLendItsJoinDate() {
        ClanPlayer canonical = record(UUID.randomUUID(), "Steve", clan("gld"), 5_000_000L);
        ClanPlayer duplicate = record(UUID.randomUUID(), "Steve", clan("nox"), OLD);

        ClanPlayerDuplicates.mergeStats(canonical, duplicate);

        assertEquals(5_000_000L, canonical.getJoinDate());
    }

    @Test
    void duplicateFromTheSameClanLendsItsOlderOrLegacyJoinDate() {
        Clan nox = clan("nox");
        ClanPlayer canonical = record(UUID.randomUUID(), "Steve", nox, 5_000_000L);

        ClanPlayerDuplicates.mergeStats(canonical, record(UUID.randomUUID(), "Steve", nox, OLD));
        assertEquals(OLD, canonical.getJoinDate());

        ClanPlayerDuplicates.mergeStats(canonical, record(UUID.randomUUID(), "Steve", nox, 0));
        assertEquals(0, canonical.getJoinDate());
        assertEquals(0, ClanPlayerDuplicates.joinDateIn(Arrays.asList(canonical), nox));
    }

    private Clan clan(String tag) {
        Clan clan = new Clan();
        clan.setTag(tag);
        clan.setColorTag(tag);
        clanManager.importClan(clan);
        return clan;
    }

    private static ClanPlayer record(UUID uuid, String name, Clan clan, long joinDate) {
        ClanPlayer cp = new ClanPlayer();
        cp.setUniqueId(uuid);
        cp.setName(name);
        cp.setClan(clan);
        cp.setJoinDate(joinDate);
        return cp;
    }

    /**
     * A member that is both loaded in memory and stored in the database
     */
    private ClanPlayer row(UUID uuid, String name, Clan clan, long joinDate) throws SQLException {
        ClanPlayer cp = record(uuid, name, clan, joinDate);
        clanManager.importClanPlayer(cp);
        sql("INSERT INTO sc_players (uuid, name, tag, join_date) VALUES ('" + uuid + "', '" + name + "', '"
                + clan.getTag() + "', " + joinDate + ")");
        return cp;
    }

    private long savedJoinDate(UUID uuid) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet res = statement.executeQuery("SELECT join_date FROM sc_players WHERE uuid = '" + uuid + "'")) {
            assertTrue(res.next());
            return res.getLong(1);
        }
    }

    private void sql(String query) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute(query);
        }
    }
}

package net.sacredlabyrinth.phaed.simpleclans.managers;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StorageManagerClanIdentityTest {

    private StorageManager storageManager;
    private Connection connection;
    private PreparedStatement statement;
    private ResultSet generatedKeys;
    private MockedStatic<SimpleClans> simpleClansStatic;
    private SimpleClans plugin;

    @BeforeEach
    void setUp() throws SQLException {
        plugin = mock(SimpleClans.class);
        SettingsManager settings = mock(SettingsManager.class);
        SyncSettingsManager syncSettings = mock(SyncSettingsManager.class);
        when(plugin.getSettingsManager()).thenReturn(settings);
        when(plugin.getSyncSettingsManager()).thenReturn(syncSettings);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("StorageManagerClanIdentityTest"));
        when(syncSettings.getMainMysqlTablePrefix()).thenReturn("sc_");
        simpleClansStatic = Mockito.mockStatic(SimpleClans.class);
        simpleClansStatic.when(SimpleClans::getInstance).thenReturn(plugin);

        storageManager = new StorageManager(plugin);
        connection = mock(Connection.class);
        statement = mock(PreparedStatement.class);
        generatedKeys = mock(ResultSet.class);

        when(connection.prepareStatement(anyString(), eq(Statement.RETURN_GENERATED_KEYS))).thenReturn(statement);
        when(statement.getGeneratedKeys()).thenReturn(generatedKeys);
    }

    @AfterEach
    void tearDown() {
        simpleClansStatic.close();
    }

    @Test
    void insertClanWritesGeneratedDatabaseId() throws SQLException {
        when(generatedKeys.next()).thenReturn(true);
        when(generatedKeys.getLong(1)).thenReturn(77L);

        Clan clan = new Clan();
        clan.setTag("abc");
        clan.setColorTag("abc");
        clan.setName("Alpha");
        clan.setFounded(System.currentTimeMillis());
        clan.setLastUsed(System.currentTimeMillis());
        storageManager.insertClan(connection, clan);

        assertEquals(77L, clan.getDatabaseId());
        verify(statement).executeUpdate();
    }

    @Test
    void missingGeneratedKeyFailsWithoutInventingIdentity() throws SQLException {
        when(generatedKeys.next()).thenReturn(false);

        Clan clan = new Clan();
        clan.setTag("abc");
        clan.setColorTag("abc");
        clan.setName("Alpha");
        clan.setFounded(System.currentTimeMillis());
        clan.setLastUsed(System.currentTimeMillis());

        assertThrows(SQLException.class, () -> storageManager.insertClan(connection, clan));
        assertEquals(0L, clan.getDatabaseId());
    }
}

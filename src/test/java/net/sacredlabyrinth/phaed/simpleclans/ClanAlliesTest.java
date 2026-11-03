package net.sacredlabyrinth.phaed.simpleclans;

import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.StorageManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClanAlliesTest {

    private MockedStatic<SimpleClans> simpleClansStatic;
    private SimpleClans plugin;
    private ClanManager clanManager;
    private StorageManager storageManager;

    @BeforeEach
    void setUp() throws Exception {
        plugin = mock(SimpleClans.class);
        clanManager = mock(ClanManager.class);
        storageManager = mock(StorageManager.class);
        when(plugin.getClanManager()).thenReturn(clanManager);
        when(plugin.getStorageManager()).thenReturn(storageManager);

        simpleClansStatic = Mockito.mockStatic(SimpleClans.class);
        simpleClansStatic.when(SimpleClans::getInstance).thenReturn(plugin);
    }

    @AfterEach
    void tearDown() {
        simpleClansStatic.close();
    }

    @Test
    void validateAlliesAndRivalsRemovesMissingClans() throws Exception {
        Clan clan = new Clan();
        clan.setTag("edge");
        clan.setName("Edge");
        addAllyTag(clan, "torns");
        addRivalTag(clan, "dead");

        when(clanManager.getClan("torns")).thenReturn(null);
        when(clanManager.getClan("dead")).thenReturn(null);

        assertTrue(clan.validateAlliesAndRivals());
        assertTrue(clan.getAllies().isEmpty());
        assertTrue(clan.getRivals().isEmpty());
    }

    @Test
    void removeAllyByTagWorksForGhostAlly() throws Exception {
        Clan issuer = new Clan();
        issuer.setTag("edge");
        issuer.setName("Edge");
        addAllyTag(issuer, "torns");

        when(clanManager.getClan("torns")).thenReturn(null);

        issuer.removeAlly("torns");

        assertTrue(issuer.getAllies().isEmpty());
        verify(storageManager).updateClan(issuer);
    }

    private static void addAllyTag(Clan clan, String tag) throws Exception {
        Field alliesField = Clan.class.getDeclaredField("allies");
        alliesField.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<String> allies = (List<String>) alliesField.get(clan);
        allies.add(tag);
    }

    private static void addRivalTag(Clan clan, String tag) throws Exception {
        Field rivalsField = Clan.class.getDeclaredField("rivals");
        rivalsField.setAccessible(true);
        @SuppressWarnings("unchecked")
        List<String> rivals = (List<String>) rivalsField.get(clan);
        rivals.add(tag);
    }
}

package net.sacredlabyrinth.phaed.simpleclans.listeners;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.MirrorClanFactory;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.UUID;
import java.util.logging.Logger;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.GLOBAL_FRIENDLY_FIRE;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.SAFE_CIVILIANS;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Same visual tag from different league groups must not be treated as same-clan FF.
 */
public class FriendlyFireMirrorIdentityTest {

    private MockedStatic<SimpleClans> simpleClansStatic;
    private SimpleClans plugin;
    private SettingsManager settingsManager;
    private ClanManager clanManager;

    @BeforeEach
    void setUp() {
        plugin = mock(SimpleClans.class);
        settingsManager = mock(SettingsManager.class);
        clanManager = mock(ClanManager.class);
        when(plugin.getSettingsManager()).thenReturn(settingsManager);
        when(plugin.getClanManager()).thenReturn(clanManager);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("FriendlyFireMirrorIdentityTest"));
        when(settingsManager.is(GLOBAL_FRIENDLY_FIRE)).thenReturn(false);
        when(settingsManager.is(SAFE_CIVILIANS)).thenReturn(false);

        simpleClansStatic = Mockito.mockStatic(SimpleClans.class);
        simpleClansStatic.when(SimpleClans::getInstance).thenReturn(plugin);
    }

    @AfterEach
    void tearDown() {
        simpleClansStatic.close();
    }

    @Test
    public void sameTagDifferentGroupsDoesNotCancelAsSameClan() {
        Clan survival = MirrorClanFactory.create(new LeagueClanRef("survival", 5, "ALPHA", "Alpha"));
        Clan oneblock = MirrorClanFactory.create(new LeagueClanRef("oneblock", 9, "ALPHA", "Alpha"));

        ClanPlayer victimCp = mock(ClanPlayer.class);
        when(victimCp.isFriendlyFire()).thenReturn(false);
        when(victimCp.getClan()).thenReturn(survival);

        Player attacker = mock(Player.class);
        when(attacker.getUniqueId()).thenReturn(UUID.randomUUID());

        EntityDamageByEntityEvent event = mock(EntityDamageByEntityEvent.class);

        FriendlyFire friendlyFire = new FriendlyFire(plugin);
        friendlyFire.process(event, attacker, victimCp, survival, oneblock);

        verify(event, never()).setCancelled(true);
        assertFalse(survival.equals(oneblock));
    }
}

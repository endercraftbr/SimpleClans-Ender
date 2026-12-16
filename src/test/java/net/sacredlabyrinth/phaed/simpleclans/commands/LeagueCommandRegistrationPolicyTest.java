package net.sacredlabyrinth.phaed.simpleclans.commands;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.commands.clan.ChatCommand;
import net.sacredlabyrinth.phaed.simpleclans.commands.general.ActiveClanSelectionCommand;
import net.sacredlabyrinth.phaed.simpleclans.commands.general.GeneralCommands;
import net.sacredlabyrinth.phaed.simpleclans.commands.general.LeagueCommands;
import net.sacredlabyrinth.phaed.simpleclans.commands.staff.LeaguePeriodAdminCommands;
import net.sacredlabyrinth.phaed.simpleclans.commands.staff.LeaguePointsAdminCommands;
import net.sacredlabyrinth.phaed.simpleclans.commands.staff.StaffCommands;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueRole;
import net.sacredlabyrinth.phaed.simpleclans.managers.LeagueManager;
import net.sacredlabyrinth.phaed.simpleclans.listeners.ActiveClanPlayerListener;
import net.sacredlabyrinth.phaed.simpleclans.listeners.EventsChatListener;
import net.sacredlabyrinth.phaed.simpleclans.listeners.FriendlyFire;
import net.sacredlabyrinth.phaed.simpleclans.listeners.PlayerDeath;
import net.sacredlabyrinth.phaed.simpleclans.listeners.SCPlayerListener;
import net.sacredlabyrinth.phaed.simpleclans.runtime.ClanRuntime;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryController;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class LeagueCommandRegistrationPolicyTest {

    @Test
    public void leagueOnlyRegistersPublicAndPeriodAdminCommands() {
        SimpleClans plugin = mock(SimpleClans.class);
        when(plugin.isLeagueOnly()).thenReturn(true);
        when(plugin.getRuntime()).thenReturn(ClanRuntime.LEAGUE_ONLY);
        when(plugin.getLeagueManager()).thenReturn(mock(LeagueManager.class));

        assertTrue(SCCommandManager.shouldRegisterCommand(plugin, LeagueCommands.class));
        assertTrue(SCCommandManager.shouldRegisterCommand(plugin, LeaguePeriodAdminCommands.class));
        assertFalse(SCCommandManager.shouldRegisterCommand(plugin, LeaguePointsAdminCommands.class));
        assertFalse(SCCommandManager.shouldRegisterCommand(plugin, ActiveClanSelectionCommand.class));
        assertFalse(SCCommandManager.shouldRegisterCommand(plugin, ChatCommand.class));
    }

    @Test
    public void nodeRegistersPointsAdminButNotPeriodAdmin() {
        SimpleClans plugin = mock(SimpleClans.class);
        when(plugin.isLeagueOnly()).thenReturn(false);
        when(plugin.getRuntime()).thenReturn(ClanRuntime.FULL);
        when(plugin.getLeagueRole()).thenReturn(LeagueRole.NODE);
        when(plugin.getLeagueManager()).thenReturn(mock(LeagueManager.class));

        assertTrue(SCCommandManager.shouldRegisterCommand(plugin, LeagueCommands.class));
        assertFalse(SCCommandManager.shouldRegisterCommand(plugin, LeaguePeriodAdminCommands.class));
        assertTrue(SCCommandManager.shouldRegisterCommand(plugin, LeaguePointsAdminCommands.class));
    }

    @Test
    public void coreInFullRuntimeRegistersPeriodAdminOnly() {
        SimpleClans plugin = mock(SimpleClans.class);
        when(plugin.isLeagueOnly()).thenReturn(false);
        when(plugin.getRuntime()).thenReturn(ClanRuntime.FULL);
        when(plugin.getLeagueRole()).thenReturn(LeagueRole.CORE);
        when(plugin.getLeagueManager()).thenReturn(mock(LeagueManager.class));

        assertTrue(SCCommandManager.shouldRegisterCommand(plugin, LeagueCommands.class));
        assertTrue(SCCommandManager.shouldRegisterCommand(plugin, LeaguePeriodAdminCommands.class));
        assertFalse(SCCommandManager.shouldRegisterCommand(plugin, LeaguePointsAdminCommands.class));
        assertFalse(SCCommandManager.shouldRegisterCommand(plugin, ActiveClanSelectionCommand.class));
    }

    @Test
    public void eventsRegistersStrictCommandAllowlist() {
        SimpleClans plugin = mock(SimpleClans.class);
        when(plugin.isLeagueOnly()).thenReturn(false);
        when(plugin.getRuntime()).thenReturn(ClanRuntime.EVENTS);
        when(plugin.getLeagueRole()).thenReturn(LeagueRole.CORE);
        when(plugin.getLeagueManager()).thenReturn(mock(LeagueManager.class));

        assertTrue(SCCommandManager.shouldRegisterCommand(plugin, ActiveClanSelectionCommand.class));
        assertTrue(SCCommandManager.shouldRegisterCommand(plugin, ChatCommand.class));
        assertTrue(SCCommandManager.shouldRegisterCommand(plugin, LeagueCommands.class));
        assertTrue(SCCommandManager.shouldRegisterCommand(plugin, LeaguePeriodAdminCommands.class));

        assertFalse(SCCommandManager.shouldRegisterCommand(plugin, GeneralCommands.class));
        assertFalse(SCCommandManager.shouldRegisterCommand(plugin, StaffCommands.class));
        assertFalse(SCCommandManager.shouldRegisterCommand(plugin, LeaguePointsAdminCommands.class));
    }

    @Test
    public void eventsRegistersStrictListenerAllowlist() {
        assertTrue(SCCommandManager.shouldRegisterListener(ClanRuntime.EVENTS, ActiveClanPlayerListener.class));
        assertTrue(SCCommandManager.shouldRegisterListener(ClanRuntime.EVENTS, EventsChatListener.class));
        assertTrue(SCCommandManager.shouldRegisterListener(ClanRuntime.EVENTS, FriendlyFire.class));
        assertTrue(SCCommandManager.shouldRegisterListener(ClanRuntime.EVENTS, InventoryController.class));

        assertFalse(SCCommandManager.shouldRegisterListener(ClanRuntime.EVENTS, SCPlayerListener.class));
        assertFalse(SCCommandManager.shouldRegisterListener(ClanRuntime.EVENTS, PlayerDeath.class));
    }

    @Test
    public void fullRuntimeRegistersNormalListeners() {
        assertTrue(SCCommandManager.shouldRegisterListener(ClanRuntime.FULL, SCPlayerListener.class));
        assertTrue(SCCommandManager.shouldRegisterListener(ClanRuntime.FULL, PlayerDeath.class));
        assertTrue(SCCommandManager.shouldRegisterListener(ClanRuntime.FULL, FriendlyFire.class));
        assertFalse(SCCommandManager.shouldRegisterListener(ClanRuntime.FULL, EventsChatListener.class));
        assertFalse(SCCommandManager.shouldRegisterListener(ClanRuntime.FULL, ActiveClanPlayerListener.class));
    }
}

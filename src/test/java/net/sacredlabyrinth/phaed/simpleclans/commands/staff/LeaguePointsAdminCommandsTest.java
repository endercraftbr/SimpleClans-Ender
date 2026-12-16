package net.sacredlabyrinth.phaed.simpleclans.commands.staff;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueScope;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsRequest;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsResult;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsStatus;
import net.sacredlabyrinth.phaed.simpleclans.managers.SyncSettingsManager;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class LeaguePointsAdminCommandsTest {

    private SimpleClans plugin;
    private LeaguePointsAdminCommands commands;
    private CommandSender sender;
    private Clan clan;

    @BeforeEach
    public void setUp() throws Exception {
        plugin = mock(SimpleClans.class);
        SyncSettingsManager syncSettings = mock(SyncSettingsManager.class);
        commands = new LeaguePointsAdminCommands();
        sender = mock(CommandSender.class);
        clan = mock(Clan.class);

        when(plugin.getSyncSettingsManager()).thenReturn(syncSettings);
        when(syncSettings.getGroupId()).thenReturn("survival");
        when(syncSettings.getServerId()).thenReturn("node-1");
        when(clan.getDatabaseId()).thenReturn(42L);
        when(clan.getTag()).thenReturn("alpha");
        when(clan.getName()).thenReturn("Alpha");
        when(sender.getName()).thenReturn("admin");

        java.lang.reflect.Field pluginField = LeaguePointsAdminCommands.class.getDeclaredField("plugin");
        pluginField.setAccessible(true);
        pluginField.set(commands, plugin);
    }

    @Test
    public void buildsCommandScopedOperationKey() {
        LeaguePointsRequest request = commands.request(clan, 10, LeagueScope.MENSAL, "event win", sender);

        assertEquals("survival", request.getClan().getGroupId());
        assertEquals(42L, request.getClan().getClanId());
        assertEquals("alpha", request.getClan().getClanTagSnapshot());
        assertEquals(10, request.getPointsDelta());
        assertTrue(Pattern.compile("command:node-1:[0-9a-f\\-]{36}").matcher(request.getOperationKey()).matches());
    }

    @Test
    public void mapsAllServiceStatusesToMessageKeys() {
        assertEquals("league.points.applied",
                commands.messageKeyForResult(LeaguePointsResult.applied(Collections.emptyList())));
        assertEquals("league.points.already_applied",
                commands.messageKeyForResult(LeaguePointsResult.alreadyApplied(Collections.emptyList())));
        assertEquals("league.points.conflict",
                commands.messageKeyForResult(LeaguePointsResult.conflict("league.points.conflict")));
        assertEquals("league.group.rejected",
                commands.messageKeyForResult(LeaguePointsResult.rejected("league.group.rejected")));
        assertEquals("league.points.transient",
                commands.messageKeyForResult(LeaguePointsResult.transientFailure("league.points.transient")));
    }

    @Test
    public void negativePointsUseRemovePath() {
        LeaguePointsRequest request = commands.request(clan, -5, LeagueScope.MENSAL, "penalty", sender);
        assertEquals(-5, request.getPointsDelta());
        assertEquals(LeaguePointsStatus.APPLIED, LeaguePointsResult.applied(Collections.emptyList()).getStatus());
    }
}

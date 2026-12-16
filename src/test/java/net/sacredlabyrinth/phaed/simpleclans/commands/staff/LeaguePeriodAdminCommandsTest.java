package net.sacredlabyrinth.phaed.simpleclans.commands.staff;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.language.LanguageResource;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueOperation;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePointEntry;
import net.sacredlabyrinth.phaed.simpleclans.managers.LeagueManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import org.bukkit.command.CommandSender;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Locale;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.LANGUAGE_SELECTOR;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class LeaguePeriodAdminCommandsTest {

    private LeaguePeriodAdminCommands commands;
    private LeagueManager leagueManager;
    private CommandSender sender;

    @BeforeEach
    public void setUp() throws Exception {
        commands = new LeaguePeriodAdminCommands();
        leagueManager = mock(LeagueManager.class);
        sender = mock(CommandSender.class);
        SimpleClans plugin = mock(SimpleClans.class);
        SettingsManager settingsManager = mock(SettingsManager.class);
        when(plugin.getSettingsManager()).thenReturn(settingsManager);
        when(settingsManager.getLanguage()).thenReturn(Locale.ENGLISH);
        when(settingsManager.is(LANGUAGE_SELECTOR)).thenReturn(false);

        java.lang.reflect.Field instanceField = SimpleClans.class.getDeclaredField("instance");
        instanceField.setAccessible(true);
        instanceField.set(null, plugin);

        java.lang.reflect.Field languageField = SimpleClans.class.getDeclaredField("languageResource");
        languageField.setAccessible(true);
        languageField.set(null, new LanguageResource());

        java.lang.reflect.Field managerField = LeaguePeriodAdminCommands.class.getDeclaredField("leagueManager");
        managerField.setAccessible(true);
        managerField.set(commands, leagueManager);

        java.lang.reflect.Field pluginField = LeaguePeriodAdminCommands.class.getDeclaredField("plugin");
        pluginField.setAccessible(true);
        pluginField.set(commands, plugin);
    }

    @Test
    public void auditUsesExplicitGroupAndClanId() {
        when(leagueManager.getAuditEntries("survival", 15L, "monthly-2026-07"))
                .thenReturn(Collections.singletonList(sampleEntry()));

        commands.entries(sender, "survival", 15L, "monthly-2026-07");

        verify(leagueManager).getAuditEntries("survival", 15L, "monthly-2026-07");
    }

    @Test
    public void auditWithoutClanFilterPassesNullGroupAndZeroId() {
        when(leagueManager.getAuditEntries(null, 0L, null))
                .thenReturn(Collections.singletonList(sampleEntry()));

        commands.entries(sender, null, null, null);

        verify(leagueManager).getAuditEntries(null, 0L, null);
    }

    private LeaguePointEntry sampleEntry() {
        return new LeaguePointEntry(1L, 1L,
                new LeagueClanRef("survival", 15L, "alpha", "Alpha"),
                "Survival", 5, "test", LeagueOperation.ADD_MENSAL,
                LocalDateTime.of(2026, 7, 1, 12, 0), "admin", "node-1", "op-1");
    }
}

package net.sacredlabyrinth.phaed.simpleclans.managers;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class LeagueSettingsManagerTest {

    @Test
    public void readsLeagueRulesFromDedicatedFile() throws IOException {
        LeagueSettingsManager manager = manager("enabled: false\n"
                + "time-zone: UTC\n"
                + "groups:\n  survival:\n    display-name: Survival\n"
                + "monthly:\n  display-name-format: Monthly %month%/%year%\n");

        assertFalse(manager.isEnabled());
        assertEquals("UTC", manager.getTimeZone());
        assertEquals("Survival", manager.getGroups().get("survival"));
        assertEquals("Monthly %month%/%year%", manager.getMonthlyDisplayNameFormat());
    }

    @Test
    public void reloadReadsUpdatedLeagueRules() throws IOException {
        File file = Files.createTempFile("simpleclans-league", ".yml").toFile();
        Files.write(file.toPath(), "enabled: false\n".getBytes(StandardCharsets.UTF_8));
        LeagueSettingsManager manager = new LeagueSettingsManager(file);

        Files.write(file.toPath(), "enabled: true\n".getBytes(StandardCharsets.UTF_8));
        manager.reload();

        assertTrue(manager.isEnabled());
    }

    @Test
    public void createsLeagueFileFromDefaults() throws IOException {
        File directory = Files.createTempDirectory("simpleclans-league-defaults").toFile();
        SimpleClans plugin = mock(SimpleClans.class);
        when(plugin.getDataFolder()).thenReturn(directory);
        when(plugin.getResource("league.yml")).thenReturn(new ByteArrayInputStream(
                "enabled: true\ngroups:\n  survival:\n    display-name: Survival\n".getBytes(StandardCharsets.UTF_8)));
        doAnswer(invocation -> {
            Files.write(new File(directory, "league.yml").toPath(),
                    "enabled: true\ngroups:\n  survival:\n    display-name: Survival\n".getBytes(StandardCharsets.UTF_8));
            return null;
        }).when(plugin).saveResource("league.yml", false);

        LeagueSettingsManager manager = new LeagueSettingsManager(plugin);

        assertTrue(new File(directory, "league.yml").isFile());
        assertTrue(manager.isEnabled());
        assertEquals("Survival", manager.getGroups().get("survival"));
    }

    private LeagueSettingsManager manager(String yaml) throws IOException {
        File file = Files.createTempFile("simpleclans-league", ".yml").toFile();
        Files.write(file.toPath(), yaml.getBytes(StandardCharsets.UTF_8));
        return new LeagueSettingsManager(file);
    }
}

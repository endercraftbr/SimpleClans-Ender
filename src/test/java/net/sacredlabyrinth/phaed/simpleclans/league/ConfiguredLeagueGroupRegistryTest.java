package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.managers.LeagueSettingsManager;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class ConfiguredLeagueGroupRegistryTest {

    @Test
    public void loadsCanonicalGroups() {
        LeagueSettingsManager settings = settingsWith("survival", "Survival", "oneblock", "OneBlock");

        ConfiguredLeagueGroupRegistry registry = new ConfiguredLeagueGroupRegistry(settings);

        assertEquals("Survival", registry.findDisplayName("survival").orElse(""));
        assertEquals("OneBlock", registry.findDisplayName("oneblock").orElse(""));
        assertEquals(2, registry.getGroups().size());
    }

    @Test
    public void rejectsEmptyDisplayName() {
        LeagueSettingsManager settings = settingsWith("survival", "");

        assertThrows(IllegalStateException.class, () -> new ConfiguredLeagueGroupRegistry(settings));
    }

    @Test
    public void rejectsWhitespaceOnlyGroupId() {
        Map<String, String> groups = new HashMap<>();
        groups.put("   ", "Survival");

        assertThrows(IllegalStateException.class, () -> new ConfiguredLeagueGroupRegistry(groups));
    }

    @Test
    public void findDisplayNameTrimsGroupId() {
        Map<String, String> groups = new HashMap<>();
        groups.put("survival", "Survival");
        ConfiguredLeagueGroupRegistry registry = new ConfiguredLeagueGroupRegistry(groups);

        assertTrue(registry.findDisplayName(" survival ").isPresent());
        assertFalse(registry.findDisplayName("unknown").isPresent());
    }

    private LeagueSettingsManager settingsWith(String... entries) {
        LeagueSettingsManager settings = mock(LeagueSettingsManager.class);
        Map<String, String> groups = new HashMap<>();
        for (int i = 0; i < entries.length; i += 2) {
            groups.put(entries[i], entries[i + 1]);
        }
        when(settings.getGroups()).thenReturn(groups);
        return settings;
    }
}

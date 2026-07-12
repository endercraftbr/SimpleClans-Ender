package net.endercraft.clanleague.service;

import net.endercraft.clanleague.config.LeagueSettings;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ConfiguredLeagueGroupRegistryTest {

    @Test
    public void loadsCanonicalGroups() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new java.io.StringReader(
                "role: core\n"
                        + "mysql:\n"
                        + "  host: localhost\n"
                        + "  database: clanleague\n"
                        + "  username: clanleague\n"
                        + "groups:\n"
                        + "  survival:\n"
                        + "    display-name: Survival\n"
                        + "  oneblock:\n"
                        + "    display-name: OneBlock\n"));
        LeagueSettings settings = LeagueSettings.load(config);

        ConfiguredLeagueGroupRegistry registry = new ConfiguredLeagueGroupRegistry(settings);

        assertEquals("Survival", registry.findDisplayName("survival").orElse(""));
        assertEquals("OneBlock", registry.findDisplayName("oneblock").orElse(""));
        assertEquals(2, registry.getGroups().size());
    }

    @Test
    public void rejectsEmptyDisplayName() {
        Map<String, String> groups = new HashMap<>();
        groups.put("survival", "");

        assertThrows(IllegalStateException.class, () -> new ConfiguredLeagueGroupRegistry(groups));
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
}

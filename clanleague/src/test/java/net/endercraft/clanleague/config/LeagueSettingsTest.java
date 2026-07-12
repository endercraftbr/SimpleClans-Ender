package net.endercraft.clanleague.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LeagueSettingsTest {

    @Test
    public void loadsNodeSettings() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new java.io.StringReader(
                "role: node\n"
                        + "server-id: survival-01\n"
                        + "group-id: survival\n"
                        + "time-zone: America/Sao_Paulo\n"
                        + "monthly-display-name-format: 'Mensal {year}-{month}'\n"
                        + "mysql:\n"
                        + "  host: localhost\n"
                        + "  database: clanleague\n"
                        + "  username: clanleague\n"
                        + "groups:\n"
                        + "  survival:\n"
                        + "    display-name: Survival\n"));

        LeagueSettings settings = LeagueSettings.load(config);

        assertEquals("survival", settings.getGroupId());
        assertEquals("localhost", settings.getMysqlHost());
        assertEquals("Survival", settings.getGroups().get("survival"));
    }

    @Test
    public void nodeWithoutGroupIdFails() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new java.io.StringReader(
                "role: node\n"
                        + "mysql:\n"
                        + "  host: localhost\n"
                        + "  database: clanleague\n"
                        + "  username: clanleague\n"));

        assertThrows(IllegalStateException.class, () -> LeagueSettings.load(config));
    }

    @Test
    public void coreMayOmitGroupId() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new java.io.StringReader(
                "role: core\n"
                        + "mysql:\n"
                        + "  host: localhost\n"
                        + "  database: clanleague\n"
                        + "  username: clanleague\n"));

        LeagueSettings settings = LeagueSettings.load(config);

        assertTrue(settings.getGroupId().isEmpty());
    }

    @Test
    public void mysqlHostRequired() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new java.io.StringReader(
                "role: core\n"
                        + "mysql:\n"
                        + "  database: clanleague\n"
                        + "  username: clanleague\n"));

        assertThrows(IllegalStateException.class, () -> LeagueSettings.load(config));
    }
}

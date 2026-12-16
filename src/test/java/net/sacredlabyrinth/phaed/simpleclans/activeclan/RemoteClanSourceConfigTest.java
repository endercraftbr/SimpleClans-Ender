package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RemoteClanSourceConfigTest {

    @Test
    void parsesConfiguredSources() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("clan-sources.survival.mysql.host", "db1");
        config.set("clan-sources.survival.mysql.port", 3307);
        config.set("clan-sources.survival.mysql.database", "sc_survival");
        config.set("clan-sources.survival.mysql.username", "reader");
        config.set("clan-sources.survival.mysql.password", "secret");
        config.set("clan-sources.survival.mysql.table-prefix", "sc_");
        config.set("clan-sources.oneblock.mysql.host", "db2");
        config.set("clan-sources.oneblock.mysql.database", "sc_oneblock");
        config.set("clan-sources.oneblock.mysql.username", "reader");
        config.set("clan-sources.oneblock.mysql.password", "secret");

        Map<String, RemoteClanSourceConfig> sources =
                RemoteClanSourceConfig.fromSection(config.getConfigurationSection("clan-sources"));

        assertEquals(2, sources.size());
        RemoteClanSourceConfig survival = sources.get("survival");
        assertEquals("db1", survival.getHost());
        assertEquals(3307, survival.getPort());
        assertEquals("sc_survival", survival.getDatabase());
        assertEquals("sc_players", survival.table("players"));

        RemoteClanSourceConfig oneblock = sources.get("oneblock");
        assertEquals("sc_", oneblock.getTablePrefix());
        assertEquals(3306, oneblock.getPort());
    }

    @Test
    void returnsEmptyMapWhenSectionMissing() {
        Map<String, RemoteClanSourceConfig> sources = RemoteClanSourceConfig.fromSection(null);

        assertEquals(0, sources.size());
    }

    @Test
    void rejectsInvalidTablePrefix() {
        assertThrows(IllegalArgumentException.class, () -> new RemoteClanSourceConfig(
                "survival", "localhost", 3306, "db", "user", "", "bad-prefix!"));
    }

    @Test
    void rejectsMissingMysqlSection() {
        YamlConfiguration config = new YamlConfiguration();
        config.set("clan-sources.survival.other", "value");

        assertThrows(IllegalArgumentException.class, () ->
                RemoteClanSourceConfig.fromSection(config.getConfigurationSection("clan-sources")));
    }

    @Test
    void rejectsEmptyGroupId() {
        assertThrows(IllegalArgumentException.class, () -> new RemoteClanSourceConfig(
                "  ", "localhost", 3306, "db", "user", "", "sc_"));
    }
}

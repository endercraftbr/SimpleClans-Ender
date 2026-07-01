package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MenuManagerTest {

    @Test
    void parsesBundledMainMenuResource() {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("menus/main.yml")) {
            assertNotNull(in, "menus/main.yml must be packaged for runtime copyDefaults");
            MenuDefinition main = MenuYamlParser.parse("main",
                    YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));

            assertEquals(27, main.getSize());
            assertEquals("Clã", main.getTitle());
            assertTrue(main.getItems().containsKey("roster"));
            assertEquals(11, main.getItems().get("roster").getSlot());
        } catch (Exception ex) {
            throw new AssertionError(ex);
        }
    }

    @Test
    void parsesBundledCommonResource() {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("menus/_common.yml")) {
            assertNotNull(in, "menus/_common.yml must be packaged for runtime copyDefaults");
            assertEquals("&7Carregando...", MenuYamlParser.parseCommon(
                    YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8))).get("loading"));
        } catch (Exception ex) {
            throw new AssertionError(ex);
        }
    }
}

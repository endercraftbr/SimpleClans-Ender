package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import org.bukkit.entity.Player;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class MenuManagerTest {

    @Test
    void parsesBundledMainMenuResource() {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("menus/main.yml")) {
            assertNotNull(in, "menus/main.yml must be packaged for runtime copyDefaults");
            MenuDefinition main = MenuYamlParser.parse("main",
                    YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));

            assertEquals(54, main.getSize());
            assertEquals("Clã", main.getTitle());
            assertTrue(main.getItems().containsKey("roster"));
            assertEquals(11, main.getItems().get("roster").getSlot());
            assertTrue(main.getItems().containsKey("monthly"));
            assertTrue(main.getItems().containsKey("season"));
            assertTrue(main.getItems().containsKey("history"));
            assertFalse(main.getItems().containsKey("create_clan"));
            assertFalse(main.getItems().containsKey("pending_invites"));
        } catch (Exception ex) {
            throw new AssertionError(ex);
        }
    }

    @Test
    void parsesBundledNoClanMenuResource() {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("menus/no-clan.yml")) {
            assertNotNull(in, "menus/no-clan.yml must be packaged for players without a clan");
            MenuDefinition noClan = MenuYamlParser.parse("no-clan",
                    YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));

            assertEquals(36, noClan.getSize());
            assertTrue(noClan.getItems().containsKey("language_selector"));
            assertTrue(noClan.getItems().containsKey("create_clan"));
            assertTrue(noClan.getItems().containsKey("pending_invites"));
        } catch (Exception ex) {
            throw new AssertionError(ex);
        }
    }

    @Test
    void selectsTheDedicatedMenuWhenViewerHasNoClan() {
        MenuContext context = new MenuContext(mock(Player.class));

        assertEquals("no-clan", MenuManager.getMainMenuId(context));

        context.setClan(mock(Clan.class));
        assertEquals("main", MenuManager.getMainMenuId(context));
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

    @Test
    void parsesBundledClanListOpensProfile() {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("menus/clan-list.yml")) {
            assertNotNull(in, "menus/clan-list.yml must be packaged");
            MenuDefinition clanList = MenuYamlParser.parse("clan-list",
                    YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
            String action = clanList.getTemplate("clan_entry").clickBindings().values().iterator().next()
                    .actions().get(0);

            assertEquals("[OPEN_FRAME] clan-profile", action);
        } catch (Exception ex) {
            throw new AssertionError(ex);
        }
    }
}

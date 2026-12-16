package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.inventory.ClickType;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MenuYamlParserTest {

    @Test
    void parsesMenuWithItemsTemplatesAndListControls() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new java.io.StringReader(
                "title: '&bTest'\n"
                        + "size: 45\n"
                        + "list-controls: true\n"
                        + "items:\n"
                        + "  back:\n"
                        + "    slot: 49\n"
                        + "    material: ARROW\n"
                        + "    display-name: '&fBack'\n"
                        + "    click: LEFT\n"
                        + "    actions:\n"
                        + "      - '[CLOSE_INVENTORY]'\n"
                        + "templates:\n"
                        + "  entry:\n"
                        + "    material: PAPER\n"
                        + "    display-name: '&f{name}'\n"
                        + "    lore:\n"
                        + "      - '&7Line'\n"
                        + "    click: RIGHT\n"
                        + "    actions:\n"
                        + "      - '[OPEN_FRAME] roster'\n"));

        MenuDefinition menu = MenuYamlParser.parse("test", config);

        assertEquals("test", menu.getId());
        assertEquals("&bTest", menu.getTitle());
        assertEquals(45, menu.getSize());
        assertTrue(menu.hasListControls());
        assertEquals(49, menu.getItems().get("back").getSlot());
        assertEquals("ARROW", menu.getItems().get("back").getMaterial());
        assertEquals(ClickType.LEFT, menu.getItems().get("back").clickBindings().get("LEFT").getClickType());
        assertEquals("[CLOSE_INVENTORY]", menu.getItems().get("back").clickBindings().get("LEFT").actions().get(0));
        assertEquals(-1, menu.getTemplate("entry").getSlot());
        assertEquals(ClickType.RIGHT, menu.getTemplate("entry").clickBindings().get("RIGHT").getClickType());
    }

    @Test
    void parsesCommonKeys() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new java.io.StringReader(
                "loading: '&7Loading...'\n"
                        + "back: '&fBack'\n"));

        Map<String, String> common = MenuYamlParser.parseCommon(config);

        assertEquals("&7Loading...", common.get("loading"));
        assertEquals("&fBack", common.get("back"));
    }

    @Test
    void commonValuesSupportColorParsing() {
        Map<String, String> common = MenuYamlParser.parseCommon(YamlConfiguration.loadConfiguration(
                new java.io.StringReader("back: '&cVoltar'\n")));

        assertEquals("§cVoltar", ChatUtils.parseColors(common.get("back")));
    }

    @Test
    void treatsDefaultListControlsAsEnabled() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new java.io.StringReader(
                "title: Test\nlist-controls: default\n"));

        MenuDefinition menu = MenuYamlParser.parse("list", config);

        assertTrue(menu.hasListControls());
    }

    @Test
    void parsesMultiClickBindings() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new java.io.StringReader(
                "title: Test\n"
                        + "items:\n"
                        + "  home:\n"
                        + "    slot: 1\n"
                        + "    material: BED\n"
                        + "    clicks:\n"
                        + "      LEFT:\n"
                        + "        actions:\n"
                        + "          - '[SUBCOMMAND] home tp'\n"
                        + "      RIGHT:\n"
                        + "        permission: simpleclans.leader.home\n"
                        + "        confirmation: true\n"
                        + "        actions:\n"
                        + "          - '[SUBCOMMAND] home set'\n"));

        MenuItemDefinition home = MenuYamlParser.parse("home-menu", config).getItems().get("home");

        assertEquals(2, home.clickBindings().size());
        assertTrue(home.clickBindings().get("RIGHT").isConfirmation());
        assertEquals("simpleclans.leader.home", home.clickBindings().get("RIGHT").getPermission());
        assertFalse(home.clickBindings().get("LEFT").isConfirmation());
    }

    @Test
    void parsesOptionalSlotOnFixedTemplates() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new java.io.StringReader(
                "title: Test\n"
                        + "templates:\n"
                        + "  clan_center:\n"
                        + "    slot: 13\n"
                        + "    material: CLAN_BANNER\n"
                        + "  entry:\n"
                        + "    material: PAPER\n"));

        MenuDefinition menu = MenuYamlParser.parse("details", config);

        assertEquals(13, menu.getTemplate("clan_center").getSlot());
        assertEquals(-1, menu.getTemplate("entry").getSlot());
    }

    @Test
    void parsesRewardLoreSection() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new java.io.StringReader(
                "title: Liga\n"
                        + "reward-lore:\n"
                        + "  empty: '&cVazio'\n"
                        + "  header: '&aPremios'\n"
                        + "  line: '&6#{position} &7| &a{reward}'\n"));

        MenuDefinition menu = MenuYamlParser.parse("league", config);

        assertEquals("&cVazio", menu.getRewardLore().get("empty"));
        assertEquals("&aPremios", menu.getRewardLore().get("header"));
        assertEquals("&6#{position} &7| &a{reward}", menu.getRewardLore().get("line"));
    }

    @Test
    void parsesBundledNoClanMenu() {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("menus/no-clan.yml")) {
            assertNotNull(in);
            MenuDefinition menu = MenuYamlParser.parse("no-clan",
                    YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));
            assertTrue(menu.getItems().containsKey("create_clan"));
        } catch (Exception ex) {
            throw new AssertionError(ex);
        }
    }
}

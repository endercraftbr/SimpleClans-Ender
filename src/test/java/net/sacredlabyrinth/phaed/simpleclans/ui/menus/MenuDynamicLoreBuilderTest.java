package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.league.LeagueReward;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueRewardTarget;
import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MenuDynamicLoreBuilderTest {

    @Test
    void expandsRewardPlaceholderInLore() {
        List<String> lore = Arrays.asList(
                "&7Descricao",
                "",
                "{league_rewards}",
                "",
                "&aClique");

        List<String> expanded = MenuDynamicLoreBuilder.expandPlaceholder(lore, Arrays.asList(
                "&aPREMIOS",
                "&6#1 &7| &a1000 coins"));

        assertEquals(6, expanded.size());
        assertEquals("&7Descricao", expanded.get(0));
        assertEquals("", expanded.get(1));
        assertEquals("&aPREMIOS", expanded.get(2));
        assertEquals("&6#1 &7| &a1000 coins", expanded.get(3));
        assertEquals("", expanded.get(4));
        assertEquals("&aClique", expanded.get(5));
    }

    @Test
    void buildsRewardLinesFromTemplates() {
        Map<String, String> templates = new LinkedHashMap<>();
        templates.put("header", "&aPREMIOS");
        templates.put("line", "&6#{position} &7| &a{reward}");
        templates.put("default", "&7Padrao");

        LeagueReward reward = new LeagueReward(1, LeagueRewardTarget.CLAN,
                Collections.singletonList("1000 coins"), Collections.emptyList());
        List<String> lines = MenuDynamicLoreBuilder.buildRewardLines(Collections.singletonList(reward), templates);

        assertEquals(2, lines.size());
        assertEquals(ChatUtils.parseColors("&aPREMIOS"), lines.get(0));
        assertEquals(ChatUtils.parseColors("&6#1 &7| &a1000 coins"), lines.get(1));
    }

    @Test
    void buildsEmptyRewardLineWhenNoRewardsConfigured() {
        Map<String, String> templates = new LinkedHashMap<>();
        templates.put("empty", "&cNenhuma premiacao");

        List<String> lines = MenuDynamicLoreBuilder.buildRewardLines(Collections.emptyList(), templates);

        assertEquals(1, lines.size());
        assertEquals(ChatUtils.parseColors("&cNenhuma premiacao"), lines.get(0));
    }

    @Test
    void parsesBundledLeagueMenuRewardLore() throws Exception {
        try (java.io.InputStream in = getClass().getClassLoader().getResourceAsStream("menus/league.yml")) {
            assertTrue(in != null, "menus/league.yml must be packaged");
            MenuDefinition menu = MenuYamlParser.parse("league",
                    org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(
                            new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)));

            assertEquals("&aPREMIAÇÕES", menu.getRewardLore().get("header"));
            assertTrue(menu.getItems().get("monthly").lore().contains("{league_rewards}"));
            assertTrue(menu.getItems().get("history").getDynamicLore() == null);
        }
    }
}

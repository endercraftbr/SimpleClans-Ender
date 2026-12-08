package net.sacredlabyrinth.phaed.simpleclans.utils;


import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.Helper;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class ChatUtilsTest {

    @Test
    public void getLastColors() {
        String lastColors = ChatUtils.getLastColors("§aa mensagem§x termina com §4vermelho");
        assertEquals("§4", lastColors);

        lastColors = ChatUtils.getLastColors("§aa mensagem§x termina com §a§4vermelho");
        assertEquals("§a§4", lastColors);

        lastColors = ChatUtils.getLastColors("§aa mensagem§x termina com §a§4ver§fmel§§§§§§§§§§ho");
        assertEquals("§f", lastColors);

        lastColors = ChatUtils.getLastColors("§aa mensagem§x termina com");
        assertEquals("§x", lastColors);

        lastColors = ChatUtils.getLastColors("§aa mensagem§ ax termina com");
        assertEquals("§a", lastColors);
    }

    @Test
    public void parseColors() {
        assertEquals("Hello", ChatUtils.parseColors("Hello"));
        assertEquals("§aHello §x§a§a§a§a§a§aWorld", ChatUtils.parseColors("&aHello &#aaaaaaWorld"));
    }

    @Test
    void parseColorsMiniMessageHex() {
        String parsed = ChatUtils.parseColors("<#d919ff>TAG");
        assertTrue(parsed.contains("TAG"), () -> "Expected TAG in: " + parsed);
        assertNotEquals("TAG", parsed);
        assertEquals("TAG", ChatUtils.stripColors(parsed));
    }

    @Test
    void parseColorsMiniMessageColorAndDecoration() {
        String parsed = ChatUtils.parseColors("<red><bold>Lider");
        assertTrue(parsed.contains("Lider"), () -> "Expected Lider in: " + parsed);
        assertTrue(parsed.contains("§c"), () -> "Expected red color in: " + parsed);
        assertTrue(parsed.contains("§l"), () -> "Expected bold in: " + parsed);
    }

    @Test
    void stripColorsMiniMessage() {
        assertEquals("ABC", ChatUtils.stripColors("<gradient:red:blue>ABC"));
    }

    @Test
    void cleanTagStripsMiniMessage() {
        assertEquals("edge", Helper.cleanTag("<#d919ff>Edge"));
    }

    @Test
    void containsFormatting() {
        assertFalse(ChatUtils.containsFormatting("plain"));
        assertTrue(ChatUtils.containsFormatting("&aColored"));
        assertTrue(ChatUtils.containsFormatting("<red>Colored"));
        assertFalse(ChatUtils.containsFormatting("angle < bracket"));
    }

    @Test
    void parseColorsSafeStripsMalformedGradient() {
        // missing ':' between the two colors
        assertEquals("Moderador", ChatUtils.parseColorsSafe("<gradient:#000000#FFFFFF>Moderador</gradient>"));
    }

    @Test
    void parseColorsSafeStripsUnknownTags() {
        assertEquals("Lider", ChatUtils.parseColorsSafe("<foo>Lider</foo>"));
    }

    @Test
    void parseColorsSafeKeepsValidFormatting() {
        assertEquals(ChatUtils.parseColors("<gradient:red:blue>Lider"),
                ChatUtils.parseColorsSafe("<gradient:red:blue>Lider"));
        assertEquals("§cLider", ChatUtils.parseColorsSafe("&cLider"));
        assertEquals("plain", ChatUtils.parseColorsSafe("plain"));
    }

    @Test
    void isValidMiniMessage() {
        assertTrue(ChatUtils.isValidMiniMessage("plain text"));
        assertTrue(ChatUtils.isValidMiniMessage("<red>Valid"));
        assertFalse(ChatUtils.isValidMiniMessage("<foo>Invalid"));
        assertFalse(ChatUtils.isValidMiniMessage("<gradient:#000000#FFFFFF>Invalid</gradient>"));
        assertTrue(ChatUtils.isValidMiniMessage("<gradient:#000000:#FFFFFF>Valid</gradient>"));
    }

    @Test
    void parseColorsIgnoresCommandParameterPlaceholders() {
        String parsed = ChatUtils.parseColors("&f<membro>");
        assertTrue(parsed.contains("<membro>"), () -> "Expected placeholder preserved in: " + parsed);
        assertTrue(parsed.contains("§f"), () -> "Expected white color in: " + parsed);
    }

    @Test
    void isClanTagPresentInChatDetectsPlaceholders() {
        assertTrue(ChatUtils.isClanTagPresentInChat(
                "%simpleclans_tag_label% %player%: %message%", "", "", "§cDRAGON", "§cDRAGON"));
        assertTrue(ChatUtils.isClanTagPresentInChat(
                "%simpleclans_clan_color_tag% %player%: %message%", "", "", "§cDRAGON", "§cDRAGON"));
        assertTrue(ChatUtils.isClanTagPresentInChat(
                "{clan} %player%: %message%", "", "", "§cDRAGON", "§cDRAGON"));
    }

    @Test
    void isClanTagPresentInChatDetectsResolvedPrefix() {
        String gradientTag = ChatUtils.parseColors("<gradient:red:blue>DRAGON");
        assertTrue(ChatUtils.isClanTagPresentInChat(
                "%1$s: %2$s", gradientTag, "VinizeiJr_", gradientTag + " .", gradientTag));
    }

    @Test
    void isClanTagPresentInChatDetectsUnresolvedPrefixPlaceholder() {
        assertTrue(ChatUtils.isClanTagPresentInChat(
                "%1$s: %2$s", "%simpleclans_clan_color_tag% ", "VinizeiJr_", "§cDRAGON .", "§cDRAGON"));
    }

    @Test
    void isClanTagPresentInChatDetectsResolvedPrefixOnly() {
        String colorTag = ChatUtils.parseColors("<gradient:red:blue>DRAGON");
        assertTrue(ChatUtils.isClanTagPresentInChat("", colorTag, null, colorTag + " .", colorTag));
    }

    @Test
    void isClanTagPresentInChatAllowsPrependWhenAbsent() {
        assertFalse(ChatUtils.isClanTagPresentInChat(
                "%1$s: %2$s", "§7[g] §fTEK KNIGHT", "VinizeiJr_", "§cDRAGON .", "§cDRAGON"));
    }

    @Test
    void formatBracketedTagResetsColorBeforeClosingBracket() {
        SettingsManager settings = mock(SettingsManager.class);
        when(settings.getColored(SettingsManager.ConfigField.TAG_BRACKET_COLOR)).thenReturn("§e");
        when(settings.getColored(SettingsManager.ConfigField.TAG_DEFAULT_COLOR)).thenReturn("§7");
        when(settings.getString(SettingsManager.ConfigField.TAG_BRACKET_LEFT)).thenReturn("");
        when(settings.getString(SettingsManager.ConfigField.TAG_BRACKET_RIGHT)).thenReturn("");

        Clan clan = mock(Clan.class);
        when(clan.getColorTag()).thenReturn("§x§0§0§f§f§f§fEdge");

        String formatted = ChatUtils.formatBracketedTag(clan, settings);

        assertTrue(formatted.contains("§r§e]"), () -> "Expected reset before closing bracket, got: " + formatted);
    }
}

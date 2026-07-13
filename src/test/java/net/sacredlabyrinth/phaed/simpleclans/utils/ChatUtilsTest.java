package net.sacredlabyrinth.phaed.simpleclans.utils;


import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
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

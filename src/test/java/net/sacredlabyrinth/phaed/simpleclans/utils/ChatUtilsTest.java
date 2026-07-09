package net.sacredlabyrinth.phaed.simpleclans.utils;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.PAGE_CLAN_NAME_COLOR;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.REQUIRE_VERIFICATION;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.TAG_BRACKET_COLOR;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.TAG_BRACKET_LEFT;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.TAG_BRACKET_RIGHT;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.TAG_DEFAULT_COLOR;
import static org.junit.jupiter.api.Assertions.assertEquals;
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
    public void formatClanLineResetsColorAfterTag() {
        net.sacredlabyrinth.phaed.simpleclans.Clan clan = new net.sacredlabyrinth.phaed.simpleclans.Clan();
        clan.setColorTag("&aYOKI");
        clan.setName("FAROFA");
        clan.setVerified(true);

        SettingsManager settings = Mockito.mock(SettingsManager.class);
        when(settings.getColored(TAG_BRACKET_COLOR)).thenReturn("§b");
        when(settings.getColored(TAG_DEFAULT_COLOR)).thenReturn("§8");
        when(settings.getColored(PAGE_CLAN_NAME_COLOR)).thenReturn("§b");
        when(settings.getString(TAG_BRACKET_LEFT)).thenReturn("");
        when(settings.getString(TAG_BRACKET_RIGHT)).thenReturn("");
        when(settings.is(REQUIRE_VERIFICATION)).thenReturn(false);

        try (MockedStatic<SimpleClans> simpleClans = Mockito.mockStatic(SimpleClans.class)) {
            SimpleClans plugin = Mockito.mock(SimpleClans.class);
            simpleClans.when(SimpleClans::getInstance).thenReturn(plugin);
            when(plugin.getSettingsManager()).thenReturn(settings);

            String formatted = ChatUtils.formatClanLine(clan, settings);

            assertEquals("§b[§8§aYOKI§r§b] §bFAROFA", formatted);
        }
    }

    @Test
    public void stripColors() {
        assertEquals("Hello", ChatUtils.stripColors("Hello"));
        assertEquals("&xHello", ChatUtils.stripColors("&xHello"));
        assertEquals("Hello", ChatUtils.stripColors("&#000000&#000000Hello"));
        assertEquals("&aHello", ChatUtils.stripColors("&#000000&&#000000aHello"));

    }
}

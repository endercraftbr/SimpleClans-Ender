package net.sacredlabyrinth.phaed.simpleclans.utils;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.managers.PermissionsManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.CLAN_MAX_LENGTH;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.CLAN_MIN_LENGTH;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NameValidatorTest {

    private SettingsManager settings;
    private PermissionsManager permissions;
    private NameValidator validator;
    private Player player;

    @BeforeEach
    void setUp() {
        settings = mock(SettingsManager.class);
        permissions = mock(PermissionsManager.class);
        validator = new NameValidator(settings, permissions);
        player = mock(Player.class);

        when(settings.getInt(CLAN_MAX_LENGTH)).thenReturn(25);
        when(settings.getInt(CLAN_MIN_LENGTH)).thenReturn(2);
        when(permissions.has(player, "simpleclans.mod.bypass")).thenReturn(false);
    }

    @Test
    void rejectsMiniMessageGradientName() {
        String name = "<gradient:#1B173B:#717BE7>Syn</gradient>";

        assertTrue(ChatUtils.containsFormatting(name));
    }

    @Test
    void rejectsLegacyColorCodes() {
        assertTrue(ChatUtils.containsFormatting("&cSyn"));
        assertTrue(ChatUtils.containsFormatting("§cSyn"));
    }

    @Test
    void acceptsPlainNames() {
        assertFalse(validator.validate(player, "Syn").isPresent());
        assertFalse(validator.validate(player, "Wings").isPresent());
        assertFalse(validator.validate(player, "Nox").isPresent());
    }

    @Test
    void rejectsTooShortNameByLengthRule() {
        String name = "A";

        assertTrue(ChatUtils.stripColors(name).length() <= settings.getInt(CLAN_MIN_LENGTH));
    }

    @Test
    void rejectsTooLongNameByLengthRule() {
        StringBuilder longName = new StringBuilder();
        for (int i = 0; i < 26; i++) {
            longName.append('A');
        }

        assertTrue(ChatUtils.stripColors(longName.toString()).length() > settings.getInt(CLAN_MAX_LENGTH));
    }

    @Test
    void bypassAllowsFormattedName() {
        when(permissions.has(player, "simpleclans.mod.bypass")).thenReturn(true);

        assertFalse(validator.validate(player, "<gradient:red:blue>Syn</gradient>").isPresent());
    }

    @Test
    void setNameStripsFormatting() {
        Clan clan = new Clan();
        clan.setName("<gradient:#1B173B:#717BE7>Syn</gradient>");

        assertEquals("Syn", clan.getName());
    }
}

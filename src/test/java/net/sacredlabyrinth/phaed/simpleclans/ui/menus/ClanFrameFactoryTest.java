package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ClanFrameFactoryTest {

    @Test
    void isClanMemberReturnsTrueForImportedMember() {
        Player viewer = mock(Player.class);
        Clan clan = mock(Clan.class);
        when(clan.isMember(viewer)).thenReturn(true);

        assertTrue(ClanFrameFactory.isClanMember(clan, viewer));
    }

    @Test
    void isClanMemberReturnsFalseForVisitor() {
        Player visitor = mock(Player.class);
        Clan clan = mock(Clan.class);
        when(clan.isMember(visitor)).thenReturn(false);

        assertFalse(ClanFrameFactory.isClanMember(clan, visitor));
    }

    @Test
    void parsesBundledClanProfileMenu() {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("menus/clan-profile.yml")) {
            assertNotNull(in, "menus/clan-profile.yml must be packaged");
            MenuDefinition profile = MenuYamlParser.parse("clan-profile",
                    YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));

            assertEquals(54, profile.getSize());
            assertTrue(profile.getItems().containsKey("roster"));
            assertTrue(profile.getItems().containsKey("allies"));
            assertTrue(profile.getItems().containsKey("rivals"));
            assertFalse(profile.getItems().containsKey("resign"));
            assertFalse(profile.getItems().containsKey("coords"));
            assertNotNull(profile.getTemplate("clan_center"));
        } catch (Exception ex) {
            throw new AssertionError(ex);
        }
    }

    @Test
    void profileRosterMenuHasNoInviteItem() {
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("menus/profile-roster.yml")) {
            assertNotNull(in, "menus/profile-roster.yml must be packaged");
            MenuDefinition roster = MenuYamlParser.parse("profile-roster",
                    YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8)));

            assertFalse(roster.getItems().containsKey("invite"));
            assertNotNull(roster.getTemplate("member_entry"));
        } catch (Exception ex) {
            throw new AssertionError(ex);
        }
    }
}

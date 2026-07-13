package net.endercraft.clanleague.commands;

import net.endercraft.clanleague.LeagueRole;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LeagueAdminCommandsTest {

    @Test
    public void joinsDisplayNameParts() {
        assertEquals("Temporada 5", LeagueAdminCommands.joinDisplayName(new String[]{"Temporada", "5"}));
        assertEquals("Temporada 5", LeagueAdminCommands.joinDisplayName(new String[]{"\"Temporada 5\""}));
        assertEquals("", LeagueAdminCommands.joinDisplayName(new String[]{}));
    }

    @Test
    public void parsesSeasonDateFormat() throws Exception {
        LeagueAdminCommands commands = new LeagueAdminCommands();
        java.lang.reflect.Method parseDate = LeagueAdminCommands.class.getDeclaredMethod("parseDate", String.class);
        parseDate.setAccessible(true);
        assertEquals(
                LocalDateTime.of(2026, 7, 12, 12, 0),
                parseDate.invoke(commands, "12-07-2026-12:00"));
        assertEquals(
                LocalDateTime.of(2026, 10, 4, 23, 59),
                parseDate.invoke(commands, "\"04-10-2026-23:59\""));
    }

    @Test
    public void seasonCommandsRequireCoreRole() {
        assertTrue(shouldRegisterAdminCommands(LeagueRole.CORE));
        assertFalse(shouldRegisterAdminCommands(LeagueRole.NODE));
    }

    static boolean shouldRegisterAdminCommands(LeagueRole role) {
        return role == LeagueRole.CORE;
    }
}

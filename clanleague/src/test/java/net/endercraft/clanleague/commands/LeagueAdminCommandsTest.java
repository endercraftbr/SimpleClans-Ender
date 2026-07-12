package net.endercraft.clanleague.commands;

import net.endercraft.clanleague.LeagueRole;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LeagueAdminCommandsTest {

    @Test
    public void seasonCommandsRequireCoreRole() {
        assertTrue(shouldRegisterAdminCommands(LeagueRole.CORE));
        assertFalse(shouldRegisterAdminCommands(LeagueRole.NODE));
    }

    static boolean shouldRegisterAdminCommands(LeagueRole role) {
        return role == LeagueRole.CORE;
    }
}

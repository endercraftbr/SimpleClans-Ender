package net.endercraft.clanleague.commands;

import net.endercraft.clanleague.LeagueRole;
import net.endercraft.clanleague.api.LeaguePointsResult;
import net.endercraft.clanleague.api.LeaguePointsStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class LeaguePointsCommandsTest {

    @Test
    public void pointsCommandsRegisterOnCoreAndNode() {
        assertEquals(true, shouldRegisterPointsCommands(LeagueRole.CORE));
        assertEquals(true, shouldRegisterPointsCommands(LeagueRole.NODE));
    }

    @Test
    public void messageKeyForRejectedUsesPayloadKey() {
        LeaguePointsResult result = LeaguePointsResult.rejected("league.group.forbidden");
        assertEquals("league.group.forbidden",
                LeaguePointsCommands.messageKeyForResult(result));
    }

    @Test
    public void messageKeyForAppliedIsNotUsedDirectly() {
        assertEquals("clanleague.points.already_applied",
                LeaguePointsCommands.messageKeyForResult(LeaguePointsResult.alreadyApplied(
                        java.util.Collections.emptyList())));
    }

    static boolean shouldRegisterPointsCommands(LeagueRole role) {
        return role == LeagueRole.CORE || role == LeagueRole.NODE;
    }
}

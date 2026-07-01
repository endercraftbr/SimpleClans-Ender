package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.RankPermission;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class MenuConditionEvaluatorTest {

    private final MenuConditionEvaluator evaluator = new MenuConditionEvaluator(null, null, null);

    @Test
    void resolvePermissionPrefersRankPermissionEnum() {
        Object permission = evaluator.resolvePermission(null, "INVITE");

        assertEquals(RankPermission.INVITE, permission);
    }

    @Test
    void resolvePermissionFallsBackToStringPermission() {
        assertEquals("simpleclans.member.roster", evaluator.resolvePermission("simpleclans.member.roster", null));
    }

    @Test
    void resolvePermissionReturnsNullWhenUnset() {
        assertNull(evaluator.resolvePermission(null, null));
    }
}

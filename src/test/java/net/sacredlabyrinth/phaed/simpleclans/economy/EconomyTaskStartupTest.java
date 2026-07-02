package net.sacredlabyrinth.phaed.simpleclans.economy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class EconomyTaskStartupTest {

    @Test
    public void memberFeeStartsOnlyOnEconomyMaster() {
        assertFalse(EconomyTaskGate.shouldStartMemberFee(true, false));
        assertTrue(EconomyTaskGate.shouldStartMemberFee(true, true));
    }

    @Test
    public void upkeepStartsOnlyOnEconomyMaster() {
        assertFalse(EconomyTaskGate.shouldStartUpkeep(true, false));
        assertTrue(EconomyTaskGate.shouldStartUpkeep(true, true));
    }

    @Test
    public void memberFeeDoesNotStartWhenDisabled() {
        assertFalse(EconomyTaskGate.shouldStartMemberFee(false, true));
    }
}

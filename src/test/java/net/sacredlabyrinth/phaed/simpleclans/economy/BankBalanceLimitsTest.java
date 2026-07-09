package net.sacredlabyrinth.phaed.simpleclans.economy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BankBalanceLimitsTest {

    @Test
    void unlimitedWhenMaxBalanceIsZeroOrNegative() {
        assertTrue(BankBalanceLimits.isUnlimited(-1));
        assertTrue(BankBalanceLimits.isUnlimited(0));
        assertEquals(100, BankBalanceLimits.capDeposit(500, 100, -1));
    }

    @Test
    void capsDepositToRemainingCapacity() {
        assertEquals(50, BankBalanceLimits.capDeposit(950, 100, 1000));
        assertEquals(0, BankBalanceLimits.capDeposit(1000, 100, 1000));
        assertEquals(0, BankBalanceLimits.capDeposit(1200, 100, 1000));
    }
}

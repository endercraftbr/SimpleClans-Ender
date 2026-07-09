package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.loggers.BankLogger;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BankHistoryFrameTest {

    @Test
    void templateIdForDeposit() {
        assertEquals("history_entry_deposit", BankHistoryFrame.templateIdFor(BankLogger.Operation.DEPOSIT));
    }

    @Test
    void templateIdForWithdraw() {
        assertEquals("history_entry_withdraw", BankHistoryFrame.templateIdFor(BankLogger.Operation.WITHDRAW));
    }

    @Test
    void templateIdForSet() {
        assertEquals("history_entry_set", BankHistoryFrame.templateIdFor(BankLogger.Operation.SET));
    }
}

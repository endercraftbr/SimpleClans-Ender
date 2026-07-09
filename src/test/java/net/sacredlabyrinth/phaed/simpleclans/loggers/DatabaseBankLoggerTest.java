package net.sacredlabyrinth.phaed.simpleclans.loggers;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.EconomyResponse;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.economy.BankTransactionRecord;
import net.sacredlabyrinth.phaed.simpleclans.economy.EconomyStorage;
import net.sacredlabyrinth.phaed.simpleclans.events.ClanBalanceUpdateEvent;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.StorageManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SyncSettingsManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.ECONOMY_BANK_HISTORY_ENABLED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DatabaseBankLoggerTest {

    private SimpleClans plugin;
    private SettingsManager settingsManager;
    private StorageManager storageManager;
    private EconomyStorage economyStorage;
    private SyncSettingsManager syncSettingsManager;
    private DatabaseBankLogger logger;

    @BeforeEach
    void setUp() {
        plugin = mock(SimpleClans.class);
        settingsManager = mock(SettingsManager.class);
        storageManager = mock(StorageManager.class);
        economyStorage = mock(EconomyStorage.class);
        syncSettingsManager = mock(SyncSettingsManager.class);

        when(plugin.getSettingsManager()).thenReturn(settingsManager);
        when(plugin.getStorageManager()).thenReturn(storageManager);
        when(plugin.getSyncSettingsManager()).thenReturn(syncSettingsManager);
        when(storageManager.getEconomyStorage()).thenReturn(economyStorage);
        when(syncSettingsManager.getEconomyGroupId()).thenReturn("survival");

        logger = new DatabaseBankLogger(plugin);
    }

    @Test
    void logsTransactionWhenEnabled() {
        when(settingsManager.is(ECONOMY_BANK_HISTORY_ENABLED)).thenReturn(true);

        Clan clan = mock(Clan.class);
        when(clan.getTag()).thenReturn("TEST");
        when(clan.getBalance()).thenReturn(150.0);

        BankOperator operator = new BankOperator("Alice", 75.0);
        BankLog bankLog = new BankLog(operator, clan, EconomyResponse.SUCCESS, BankLogger.Operation.DEPOSIT,
                ClanBalanceUpdateEvent.Cause.COMMAND, 50.0, 100.0);

        logger.log(bankLog);

        ArgumentCaptor<BankTransactionRecord> captor = ArgumentCaptor.forClass(BankTransactionRecord.class);
        verify(economyStorage).insertTransaction(captor.capture());

        BankTransactionRecord record = captor.getValue();
        assertEquals("TEST", record.getTag());
        assertEquals("survival", record.getEconomyGroup());
        assertEquals("Alice", record.getOperatorName());
        assertEquals(BankLogger.Operation.DEPOSIT, record.getOperation());
        assertEquals(ClanBalanceUpdateEvent.Cause.COMMAND, record.getCause());
        assertEquals(EconomyResponse.SUCCESS, record.getResponse());
        assertEquals(50.0, record.getAmount(), 0.001);
        assertEquals(100.0, record.getBalanceBefore(), 0.001);
        assertEquals(150.0, record.getBalanceAfter(), 0.001);
        assertEquals(75.0, record.getOperatorBalance(), 0.001);
    }

    @Test
    void skipsInsertWhenDisabled() {
        when(settingsManager.is(ECONOMY_BANK_HISTORY_ENABLED)).thenReturn(false);

        Clan clan = mock(Clan.class);
        when(clan.getBalance()).thenReturn(0.0);
        BankLog bankLog = new BankLog(new BankOperator("Alice", 0), clan, EconomyResponse.CANCELLED,
                BankLogger.Operation.WITHDRAW, ClanBalanceUpdateEvent.Cause.COMMAND, 10.0, 0.0);

        logger.log(bankLog);

        verify(economyStorage, never()).insertTransaction(any());
    }
}

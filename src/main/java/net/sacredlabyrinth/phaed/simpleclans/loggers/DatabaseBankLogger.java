package net.sacredlabyrinth.phaed.simpleclans.loggers;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.economy.BankTransactionRecord;
import org.jetbrains.annotations.NotNull;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.ECONOMY_BANK_HISTORY_ENABLED;

public final class DatabaseBankLogger implements BankLogger {

    private final SimpleClans plugin;

    public DatabaseBankLogger(@NotNull SimpleClans plugin) {
        this.plugin = plugin;
    }

    @Override
    public void log(BankLog log) {
        if (!plugin.getSettingsManager().is(ECONOMY_BANK_HISTORY_ENABLED)) {
            return;
        }

        String economyGroup = plugin.getSyncSettingsManager().getEconomyGroupId();
        BankTransactionRecord record = new BankTransactionRecord(
                log.getClan().getTag(),
                economyGroup,
                log.getOperator().getName(),
                log.getOperation(),
                log.getCause(),
                log.getEconomyResponse(),
                log.getAmount(),
                log.getBalanceBefore(),
                log.getBalanceAfter(),
                log.getOperator().getBalance(),
                log.getCreatedAt()
        );
        plugin.getStorageManager().getEconomyStorage().insertTransaction(record);
    }
}

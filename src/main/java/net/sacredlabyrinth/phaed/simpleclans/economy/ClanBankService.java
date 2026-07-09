package net.sacredlabyrinth.phaed.simpleclans.economy;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.EconomyResponse;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.events.ClanBalanceUpdateEvent;
import net.sacredlabyrinth.phaed.simpleclans.loggers.BankLogger;
import net.sacredlabyrinth.phaed.simpleclans.loggers.BankOperator;
import net.sacredlabyrinth.phaed.simpleclans.managers.PermissionsManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class ClanBankService {

    private final PermissionsManager permissions;
    private final EconomyStorage storage;
    private final Supplier<String> economyGroupSupplier;
    private final Logger logger;
    private final @Nullable SimpleClans plugin;
    private final @Nullable DoubleSupplier maxBankBalanceSupplier;

    public ClanBankService(@NotNull SimpleClans plugin) {
        this(plugin.getPermissionsManager(), plugin.getStorageManager().getEconomyStorage(),
                () -> plugin.getSyncSettingsManager().getEconomyGroupId(), plugin.getLogger(), plugin,
                () -> plugin.getSettingsManager().getDouble(SettingsManager.ConfigField.ECONOMY_MAX_BANK_BALANCE));
    }

    public ClanBankService(@NotNull PermissionsManager permissions, @NotNull EconomyStorage storage,
                           @NotNull Supplier<String> economyGroupSupplier, @NotNull Logger logger) {
        this(permissions, storage, economyGroupSupplier, logger, null, null);
    }

    private ClanBankService(@NotNull PermissionsManager permissions, @NotNull EconomyStorage storage,
                            @NotNull Supplier<String> economyGroupSupplier, @NotNull Logger logger,
                            @Nullable SimpleClans plugin, @Nullable DoubleSupplier maxBankBalanceSupplier) {
        this.permissions = permissions;
        this.storage = storage;
        this.economyGroupSupplier = economyGroupSupplier;
        this.logger = logger;
        this.plugin = plugin;
        this.maxBankBalanceSupplier = maxBankBalanceSupplier;
    }

    public @NotNull String newOperationId() {
        return UUID.randomUUID().toString();
    }

    public @NotNull BankServiceResult depositFromPlayer(@NotNull String operationId, @NotNull OfflinePlayer player,
                                                        @NotNull Clan clan, @NotNull BankOperator operator,
                                                        @NotNull ClanBalanceUpdateEvent.Cause cause, double amount) {
        if (amount < 0) {
            return result(EconomyResponse.NEGATIVE_VALUE, operationId, amount);
        }

        double amountToApply = capDepositForLiveBalance(clan, cause, amount);
        if (amountToApply <= 0 && amount > 0) {
            return result(EconomyResponse.MAX_BANK_BALANCE, operationId, amount);
        }

        if (!begin(operationId, clan, operator, BankLogger.Operation.DEPOSIT, cause, amountToApply)) {
            return replayResult(operationId, amountToApply);
        }

        if (!permissions.playerHasMoney(player, amountToApply) || !permissions.chargePlayer(player, amountToApply)) {
            storage.updateLedgerState(operationId, BankLedgerState.FAILED, "vault withdraw declined");
            return result(EconomyResponse.NOT_ENOUGH_MONEY, operationId, amountToApply);
        }
        storage.updateLedgerState(operationId, BankLedgerState.VAULT_APPLIED, null);

        EconomyResponse response;
        try {
            response = depositClan(clan, operator, cause, amountToApply, maxBankBalanceSupplier == null);
        } catch (RuntimeException ex) {
            return handleDepositClanFailure(operationId, player, clan, amountToApply,
                    "clan deposit threw exception", ex);
        }
        if (response == EconomyResponse.SUCCESS) {
            storage.updateLedgerState(operationId, BankLedgerState.CLAN_APPLIED, null);
            storage.updateLedgerState(operationId, BankLedgerState.COMPLETED, null);
            return result(EconomyResponse.SUCCESS, operationId, amountToApply);
        }

        return handleDepositClanFailure(operationId, player, clan, amountToApply,
                "clan deposit failed: " + response.name(), null);
    }

    public @NotNull BankServiceResult withdrawToPlayer(@NotNull String operationId, @NotNull OfflinePlayer player,
                                                       @NotNull Clan clan, @NotNull BankOperator operator,
                                                       @NotNull ClanBalanceUpdateEvent.Cause cause, double amount) {
        if (amount < 0) {
            return result(EconomyResponse.NEGATIVE_VALUE, operationId, amount);
        }
        if (!begin(operationId, clan, operator, BankLogger.Operation.WITHDRAW, cause, amount)) {
            return replayResult(operationId, amount);
        }

        EconomyResponse response;
        try {
            response = clan.withdraw(operator, cause, amount);
        } catch (RuntimeException ex) {
            storage.updateLedgerState(operationId, BankLedgerState.FAILED_MANUAL,
                    "clan withdraw threw exception: " + ex.getMessage());
            logManualFailure(operationId, clan, operator.getName(), amount, ex);
            return result(EconomyResponse.CANCELLED, operationId, amount);
        }
        if (response != EconomyResponse.SUCCESS) {
            storage.updateLedgerState(operationId, BankLedgerState.FAILED, "clan withdraw declined: " + response.name());
            return result(response, operationId, amount);
        }
        storage.updateLedgerState(operationId, BankLedgerState.CLAN_APPLIED, null);

        if (permissions.grantPlayer(player, amount)) {
            storage.updateLedgerState(operationId, BankLedgerState.VAULT_APPLIED, null);
            storage.updateLedgerState(operationId, BankLedgerState.COMPLETED, null);
            return result(EconomyResponse.SUCCESS, operationId, amount);
        }

        EconomyResponse revert = depositClan(clan, operator, ClanBalanceUpdateEvent.Cause.REVERT, amount, false);
        if (revert == EconomyResponse.SUCCESS) {
            storage.updateLedgerState(operationId, BankLedgerState.FAILED,
                    "vault deposit declined; clan debit reverted");
        } else {
            storage.updateLedgerState(operationId, BankLedgerState.REVERT_REQUIRED,
                    "vault deposit declined; clan revert failed: " + revert.name());
            logManualFailure(operationId, clan, operator.getName(), amount, null);
        }
        return result(EconomyResponse.CANCELLED, operationId, amount);
    }

    public @NotNull BankServiceResult depositToClan(@NotNull String operationId, @NotNull Clan clan,
                                                    @NotNull BankOperator operator,
                                                    @NotNull ClanBalanceUpdateEvent.Cause cause, double amount,
                                                    boolean enforceMaxBankBalance) {
        if (amount < 0) {
            return result(EconomyResponse.NEGATIVE_VALUE, operationId, amount);
        }
        if (enforceMaxBankBalance) {
            amount = capDepositForLiveBalance(clan, cause, amount);
        }
        if (amount <= 0) {
            return result(EconomyResponse.MAX_BANK_BALANCE, operationId, amount);
        }
        if (!begin(operationId, clan, operator, BankLogger.Operation.DEPOSIT, cause, amount)) {
            return replayResult(operationId, amount);
        }
        EconomyResponse response = depositClan(clan, operator, cause, amount,
                enforceMaxBankBalance && maxBankBalanceSupplier == null);
        if (response == EconomyResponse.SUCCESS) {
            storage.updateLedgerState(operationId, BankLedgerState.CLAN_APPLIED, null);
            storage.updateLedgerState(operationId, BankLedgerState.COMPLETED, null);
        } else {
            storage.updateLedgerState(operationId, BankLedgerState.FAILED, "clan deposit declined: " + response.name());
        }
        return result(response, operationId, amount);
    }

    public @NotNull BankServiceResult withdrawFromClan(@NotNull String operationId, @NotNull Clan clan,
                                                       @NotNull BankOperator operator,
                                                       @NotNull ClanBalanceUpdateEvent.Cause cause, double amount) {
        if (amount < 0) {
            return result(EconomyResponse.NEGATIVE_VALUE, operationId, amount);
        }
        if (!begin(operationId, clan, operator, BankLogger.Operation.WITHDRAW, cause, amount)) {
            return replayResult(operationId, amount);
        }
        EconomyResponse response = clan.withdraw(operator, cause, amount);
        if (response == EconomyResponse.SUCCESS) {
            storage.updateLedgerState(operationId, BankLedgerState.CLAN_APPLIED, null);
            storage.updateLedgerState(operationId, BankLedgerState.COMPLETED, null);
        } else {
            storage.updateLedgerState(operationId, BankLedgerState.FAILED, "clan withdraw declined: " + response.name());
        }
        return result(response, operationId, amount);
    }

    public @NotNull BankServiceResult setClanBalance(@NotNull String operationId, @NotNull Clan clan,
                                                     @NotNull BankOperator operator,
                                                     @NotNull ClanBalanceUpdateEvent.Cause cause, double amount) {
        if (amount < 0) {
            return result(EconomyResponse.NEGATIVE_VALUE, operationId, amount);
        }
        if (!begin(operationId, clan, operator, BankLogger.Operation.SET, cause, amount)) {
            return replayResult(operationId, amount);
        }
        EconomyResponse response = clan.setBalance(operator, cause, BankLogger.Operation.SET, amount);
        if (response == EconomyResponse.SUCCESS) {
            storage.updateLedgerState(operationId, BankLedgerState.CLAN_APPLIED, null);
            storage.updateLedgerState(operationId, BankLedgerState.COMPLETED, null);
        } else {
            storage.updateLedgerState(operationId, BankLedgerState.FAILED, "clan set declined: " + response.name());
        }
        return result(response, operationId, amount);
    }

    public void recoverPendingOperations() {
        List<BankLedgerRecord> pending = storage.getLedgerOperationsByStates(
                BankLedgerState.VAULT_APPLIED, BankLedgerState.REVERT_REQUIRED);
        for (BankLedgerRecord record : pending) {
            recover(record);
        }
    }

    private void recover(BankLedgerRecord record) {
        Clan clan = findClan(record.getTag());
        if (clan == null) {
            storage.updateLedgerState(record.getOperationId(), BankLedgerState.FAILED_MANUAL,
                    "clan not found during recovery");
            logManualFailure(record.getOperationId(), record.getTag(), record.getOperatorName(), record.getAmount(), null);
            return;
        }

        if (record.getState() == BankLedgerState.VAULT_APPLIED
                && record.getOperation() == BankLogger.Operation.DEPOSIT) {
            EconomyResponse response = depositClan(clan, BankOperator.INTERNAL, record.getCause(),
                    record.getAmount(), false);
            if (response == EconomyResponse.SUCCESS) {
                storage.updateLedgerState(record.getOperationId(), BankLedgerState.CLAN_APPLIED, null);
                storage.updateLedgerState(record.getOperationId(), BankLedgerState.COMPLETED, null);
            } else {
                storage.updateLedgerState(record.getOperationId(), BankLedgerState.FAILED_MANUAL,
                        "recovery clan deposit failed: " + response.name());
                logManualFailure(record.getOperationId(), clan, record.getOperatorName(), record.getAmount(), null);
            }
            return;
        }

        if (record.getState() == BankLedgerState.REVERT_REQUIRED
                && record.getOperation() == BankLogger.Operation.WITHDRAW) {
            EconomyResponse response = depositClan(clan, BankOperator.INTERNAL,
                    ClanBalanceUpdateEvent.Cause.REVERT, record.getAmount(), false);
            if (response == EconomyResponse.SUCCESS) {
                storage.updateLedgerState(record.getOperationId(), BankLedgerState.FAILED,
                        "recovered clan debit revert");
            } else {
                storage.updateLedgerState(record.getOperationId(), BankLedgerState.FAILED_MANUAL,
                        "recovery clan revert failed: " + response.name());
                logManualFailure(record.getOperationId(), clan, record.getOperatorName(), record.getAmount(), null);
            }
            return;
        }

        storage.updateLedgerState(record.getOperationId(), BankLedgerState.FAILED_MANUAL,
                "unsupported recovery state");
        logManualFailure(record.getOperationId(), clan, record.getOperatorName(), record.getAmount(), null);
    }

    private @NotNull BankServiceResult handleDepositClanFailure(@NotNull String operationId,
                                                               @NotNull OfflinePlayer player,
                                                               @NotNull Clan clan,
                                                               double amount,
                                                               @NotNull String error,
                                                               @Nullable RuntimeException exception) {
        if (permissions.grantPlayer(player, amount)) {
            storage.updateLedgerState(operationId, BankLedgerState.FAILED, error + "; vault charge refunded");
            return result(EconomyResponse.CANCELLED, operationId, amount);
        }
        storage.updateLedgerState(operationId, BankLedgerState.FAILED_MANUAL, error + "; vault refund failed");
        logManualFailure(operationId, clan, player.getName(), amount, exception);
        return result(EconomyResponse.CANCELLED, operationId, amount);
    }

    private boolean begin(@NotNull String operationId, @NotNull Clan clan, @NotNull BankOperator operator,
                          @NotNull BankLogger.Operation operation, @NotNull ClanBalanceUpdateEvent.Cause cause,
                          double amount) {
        Instant now = Instant.now();
        return storage.insertLedgerOperation(new BankLedgerRecord(operationId, clan.getTag(), economyGroup(),
                operator.getName(), operation, cause, amount, BankLedgerState.PENDING, null, now, now));
    }

    private @NotNull BankServiceResult replayResult(@NotNull String operationId, double amount) {
        Optional<BankLedgerRecord> existing = storage.getLedgerOperation(operationId);
        if (!existing.isPresent()) {
            return result(EconomyResponse.CANCELLED, operationId, amount);
        }
        BankLedgerState state = existing.get().getState();
        if (state == BankLedgerState.COMPLETED) {
            return result(EconomyResponse.SUCCESS, operationId, existing.get().getAmount());
        }
        if (state == BankLedgerState.FAILED && existing.get().getLastError() != null) {
            String error = existing.get().getLastError();
            if (error.contains(EconomyResponse.NOT_ENOUGH_BALANCE.name())) {
                return result(EconomyResponse.NOT_ENOUGH_BALANCE, operationId, existing.get().getAmount());
            }
            if (error.contains("vault withdraw declined")) {
                return result(EconomyResponse.NOT_ENOUGH_MONEY, operationId, existing.get().getAmount());
            }
        }
        return result(EconomyResponse.CANCELLED, operationId, existing.get().getAmount());
    }

    private double capDepositForLiveBalance(@NotNull Clan clan, @NotNull ClanBalanceUpdateEvent.Cause cause,
                                            double requestedAmount) {
        if (!shouldEnforceMaxBankBalance(cause) || maxBankBalanceSupplier == null) {
            return requestedAmount;
        }
        OptionalDouble balance = storage.getBalance(clan.getTag(), economyGroup());
        return BankBalanceLimits.capDeposit(balance.orElse(clan.getBalance()), requestedAmount,
                maxBankBalanceSupplier.getAsDouble());
    }

    private EconomyResponse depositClan(@NotNull Clan clan, @NotNull BankOperator operator,
                                        @NotNull ClanBalanceUpdateEvent.Cause cause, double amount,
                                        boolean enforceMaxBankBalance) {
        if (enforceMaxBankBalance || cause == ClanBalanceUpdateEvent.Cause.REVERT) {
            return clan.deposit(operator, cause, amount);
        }
        return clan.deposit(operator, cause, amount, false);
    }

    private boolean shouldEnforceMaxBankBalance(@NotNull ClanBalanceUpdateEvent.Cause cause) {
        return cause != ClanBalanceUpdateEvent.Cause.API
                && cause != ClanBalanceUpdateEvent.Cause.INTERNAL
                && cause != ClanBalanceUpdateEvent.Cause.LOADING
                && cause != ClanBalanceUpdateEvent.Cause.REVERT;
    }

    private @Nullable Clan findClan(@NotNull String tag) {
        if (plugin == null) {
            return null;
        }
        Clan clan = plugin.getStorageManager().retrieveOneClan(tag);
        if (clan != null) {
            return clan;
        }
        return plugin.getClanManager().getClan(tag);
    }

    private String economyGroup() {
        return economyGroupSupplier.get();
    }

    private @NotNull BankServiceResult result(@NotNull EconomyResponse response, @NotNull String operationId,
                                              double amount) {
        return new BankServiceResult(response, operationId, amount);
    }

    private void logManualFailure(@NotNull String operationId, @NotNull Clan clan, @Nullable String operator,
                                  double amount, @Nullable Throwable throwable) {
        logManualFailure(operationId, clan.getTag(), operator, amount, throwable);
    }

    private void logManualFailure(@NotNull String operationId, @NotNull String tag, @Nullable String operator,
                                  double amount, @Nullable Throwable throwable) {
        String message = String.format("Bank ledger requires manual review: operation_id=%s clan=%s operator=%s amount=%.2f",
                operationId, tag, operator, amount);
        if (throwable == null) {
            logger.warning(message);
        } else {
            logger.log(Level.WARNING, message, throwable);
        }
    }
}

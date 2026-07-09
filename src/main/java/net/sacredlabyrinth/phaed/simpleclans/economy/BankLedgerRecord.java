package net.sacredlabyrinth.phaed.simpleclans.economy;

import net.sacredlabyrinth.phaed.simpleclans.events.ClanBalanceUpdateEvent;
import net.sacredlabyrinth.phaed.simpleclans.loggers.BankLogger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;

public final class BankLedgerRecord {

    private final String operationId;
    private final String tag;
    private final String economyGroup;
    private final String operatorName;
    private final BankLogger.Operation operation;
    private final ClanBalanceUpdateEvent.Cause cause;
    private final double amount;
    private final BankLedgerState state;
    private final @Nullable String lastError;
    private final Instant createdAt;
    private final Instant updatedAt;

    public BankLedgerRecord(@NotNull String operationId, @NotNull String tag, @NotNull String economyGroup,
                            @NotNull String operatorName, @NotNull BankLogger.Operation operation,
                            @NotNull ClanBalanceUpdateEvent.Cause cause, double amount,
                            @NotNull BankLedgerState state, @Nullable String lastError,
                            @NotNull Instant createdAt, @NotNull Instant updatedAt) {
        this.operationId = operationId;
        this.tag = tag;
        this.economyGroup = economyGroup;
        this.operatorName = operatorName;
        this.operation = operation;
        this.cause = cause;
        this.amount = amount;
        this.state = state;
        this.lastError = lastError;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public @NotNull String getOperationId() {
        return operationId;
    }

    public @NotNull String getTag() {
        return tag;
    }

    public @NotNull String getEconomyGroup() {
        return economyGroup;
    }

    public @NotNull String getOperatorName() {
        return operatorName;
    }

    public @NotNull BankLogger.Operation getOperation() {
        return operation;
    }

    public @NotNull ClanBalanceUpdateEvent.Cause getCause() {
        return cause;
    }

    public double getAmount() {
        return amount;
    }

    public @NotNull BankLedgerState getState() {
        return state;
    }

    public @Nullable String getLastError() {
        return lastError;
    }

    public @NotNull Instant getCreatedAt() {
        return createdAt;
    }

    public @NotNull Instant getUpdatedAt() {
        return updatedAt;
    }
}

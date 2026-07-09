package net.sacredlabyrinth.phaed.simpleclans.economy;

import net.sacredlabyrinth.phaed.simpleclans.EconomyResponse;
import net.sacredlabyrinth.phaed.simpleclans.events.ClanBalanceUpdateEvent;
import net.sacredlabyrinth.phaed.simpleclans.loggers.BankLogger;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Instant;
import java.util.Objects;

public final class BankTransactionRecord {

    private final long id;
    private final String tag;
    private final String economyGroup;
    private final String operatorName;
    private final BankLogger.Operation operation;
    private final ClanBalanceUpdateEvent.Cause cause;
    private final EconomyResponse response;
    private final double amount;
    private final double balanceBefore;
    private final double balanceAfter;
    @Nullable
    private final Double operatorBalance;
    private final Instant createdAt;

    public BankTransactionRecord(@NotNull String tag, @NotNull String economyGroup, @NotNull String operatorName,
                                   @NotNull BankLogger.Operation operation, @NotNull ClanBalanceUpdateEvent.Cause cause,
                                   @NotNull EconomyResponse response, double amount, double balanceBefore, double balanceAfter,
                                   @Nullable Double operatorBalance, @NotNull Instant createdAt) {
        this(0L, tag, economyGroup, operatorName, operation, cause, response, amount, balanceBefore, balanceAfter,
                operatorBalance, createdAt);
    }

    public BankTransactionRecord(long id, @NotNull String tag, @NotNull String economyGroup, @NotNull String operatorName,
                                 @NotNull BankLogger.Operation operation, @NotNull ClanBalanceUpdateEvent.Cause cause,
                                 @NotNull EconomyResponse response, double amount, double balanceBefore, double balanceAfter,
                                 @Nullable Double operatorBalance, @NotNull Instant createdAt) {
        this.id = id;
        this.tag = Objects.requireNonNull(tag, "tag");
        this.economyGroup = Objects.requireNonNull(economyGroup, "economyGroup");
        this.operatorName = Objects.requireNonNull(operatorName, "operatorName");
        this.operation = Objects.requireNonNull(operation, "operation");
        this.cause = Objects.requireNonNull(cause, "cause");
        this.response = Objects.requireNonNull(response, "response");
        this.amount = amount;
        this.balanceBefore = balanceBefore;
        this.balanceAfter = balanceAfter;
        this.operatorBalance = operatorBalance;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    public long getId() {
        return id;
    }

    @NotNull
    public String getTag() {
        return tag;
    }

    @NotNull
    public String getEconomyGroup() {
        return economyGroup;
    }

    @NotNull
    public String getOperatorName() {
        return operatorName;
    }

    @NotNull
    public BankLogger.Operation getOperation() {
        return operation;
    }

    @NotNull
    public ClanBalanceUpdateEvent.Cause getCause() {
        return cause;
    }

    @NotNull
    public EconomyResponse getResponse() {
        return response;
    }

    public double getAmount() {
        return amount;
    }

    public double getBalanceBefore() {
        return balanceBefore;
    }

    public double getBalanceAfter() {
        return balanceAfter;
    }

    @Nullable
    public Double getOperatorBalance() {
        return operatorBalance;
    }

    @NotNull
    public Instant getCreatedAt() {
        return createdAt;
    }
}

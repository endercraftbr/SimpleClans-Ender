package net.sacredlabyrinth.phaed.simpleclans.economy;

import net.sacredlabyrinth.phaed.simpleclans.EconomyResponse;
import org.jetbrains.annotations.NotNull;

public final class BankServiceResult {

    private final EconomyResponse response;
    private final String operationId;
    private final double amount;

    public BankServiceResult(@NotNull EconomyResponse response, @NotNull String operationId, double amount) {
        this.response = response;
        this.operationId = operationId;
        this.amount = amount;
    }

    public @NotNull EconomyResponse getResponse() {
        return response;
    }

    public @NotNull String getOperationId() {
        return operationId;
    }

    public double getAmount() {
        return amount;
    }
}

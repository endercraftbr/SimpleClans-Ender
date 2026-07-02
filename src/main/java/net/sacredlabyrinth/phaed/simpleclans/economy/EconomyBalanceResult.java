package net.sacredlabyrinth.phaed.simpleclans.economy;

import java.util.OptionalDouble;

public final class EconomyBalanceResult {

    private final boolean success;
    private final double balance;

    private EconomyBalanceResult(boolean success, double balance) {
        this.success = success;
        this.balance = balance;
    }

    public static EconomyBalanceResult success(double balance) {
        return new EconomyBalanceResult(true, balance);
    }

    public static EconomyBalanceResult insufficientFunds() {
        return new EconomyBalanceResult(false, 0.0);
    }

    public boolean isSuccess() {
        return success;
    }

    public OptionalDouble getBalance() {
        return success ? OptionalDouble.of(balance) : OptionalDouble.empty();
    }
}

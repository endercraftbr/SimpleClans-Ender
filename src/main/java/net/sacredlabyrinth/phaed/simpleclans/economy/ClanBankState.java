package net.sacredlabyrinth.phaed.simpleclans.economy;

import org.jetbrains.annotations.NotNull;

import java.util.Optional;

public final class ClanBankState {

    private final double balance;
    private final boolean allowWithdraw;
    private final boolean allowDeposit;
    private final boolean feeEnabled;
    private final double feeValue;

    public ClanBankState(double balance, boolean allowWithdraw, boolean allowDeposit,
                         boolean feeEnabled, double feeValue) {
        this.balance = balance;
        this.allowWithdraw = allowWithdraw;
        this.allowDeposit = allowDeposit;
        this.feeEnabled = feeEnabled;
        this.feeValue = feeValue;
    }

    @NotNull
    public static ClanBankState defaults() {
        return new ClanBankState(0, false, true, false, 0);
    }

    public double getBalance() {
        return balance;
    }

    public boolean isAllowWithdraw() {
        return allowWithdraw;
    }

    public boolean isAllowDeposit() {
        return allowDeposit;
    }

    public boolean isFeeEnabled() {
        return feeEnabled;
    }

    public double getFeeValue() {
        return feeValue;
    }

    @NotNull
    public static Optional<ClanBankState> fromResultSet(@NotNull java.sql.ResultSet result) throws java.sql.SQLException {
        return Optional.of(new ClanBankState(
                result.getDouble("balance"),
                result.getBoolean("allow_withdraw"),
                result.getBoolean("allow_deposit"),
                result.getBoolean("fee_enabled"),
                result.getDouble("fee_value")
        ));
    }
}

package net.sacredlabyrinth.phaed.simpleclans.economy;

public final class BankBalanceLimits {

    private BankBalanceLimits() {
    }

    public static boolean isUnlimited(double maxBalance) {
        return maxBalance <= 0;
    }

    public static double capDeposit(double currentBalance, double requestedAmount, double maxBalance) {
        if (isUnlimited(maxBalance)) {
            return requestedAmount;
        }
        double remaining = maxBalance - currentBalance;
        if (remaining <= 0) {
            return 0;
        }
        return Math.min(requestedAmount, remaining);
    }
}

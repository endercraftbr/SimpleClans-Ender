package net.sacredlabyrinth.phaed.simpleclans.economy;

public final class EconomyTaskGate {

    private EconomyTaskGate() {
    }

    public static boolean shouldStartMemberFee(boolean memberFeeEnabled, boolean economyMaster) {
        return memberFeeEnabled && economyMaster;
    }

    public static boolean shouldStartUpkeep(boolean upkeepEnabled, boolean economyMaster) {
        return upkeepEnabled && economyMaster;
    }
}

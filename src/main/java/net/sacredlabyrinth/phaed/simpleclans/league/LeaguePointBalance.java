package net.sacredlabyrinth.phaed.simpleclans.league;

import java.util.ArrayList;
import java.util.List;

public final class LeaguePointBalance {

    public static final class Snapshot {
        private final int balanceBefore;
        private final int balanceAfter;

        public Snapshot(int balanceBefore, int balanceAfter) {
            this.balanceBefore = balanceBefore;
            this.balanceAfter = balanceAfter;
        }

        public int getBalanceBefore() {
            return balanceBefore;
        }

        public int getBalanceAfter() {
            return balanceAfter;
        }
    }

    private LeaguePointBalance() {
    }

    public static List<Snapshot> computeRunningBalances(List<LeaguePointEntry> entriesOrderedAsc) {
        List<Snapshot> snapshots = new ArrayList<>();
        int running = 0;
        for (LeaguePointEntry entry : entriesOrderedAsc) {
            int balanceBefore = running;
            running += entry.getPointsDelta();
            snapshots.add(new Snapshot(balanceBefore, running));
        }
        return snapshots;
    }
}

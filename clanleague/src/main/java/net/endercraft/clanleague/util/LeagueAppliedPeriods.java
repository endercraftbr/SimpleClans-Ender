package net.endercraft.clanleague.util;

import net.endercraft.clanleague.api.LeagueScope;
import net.endercraft.clanleague.domain.LeagueOperation;
import net.endercraft.clanleague.domain.LeaguePointEntry;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class LeagueAppliedPeriods {

    private LeagueAppliedPeriods() {
    }

    public static boolean isPartialBoth(LeagueScope scope, int entryCount) {
        return scope == LeagueScope.BOTH && entryCount == 1;
    }

    public static String formatLabels(List<LeaguePointEntry> entries, String monthlyLabel, String seasonLabel) {
        Set<String> labels = new LinkedHashSet<>();
        for (LeaguePointEntry entry : entries) {
            String label = labelForOperation(entry.getOperation(), monthlyLabel, seasonLabel);
            if (label != null) {
                labels.add(label);
            }
        }
        return String.join(", ", new ArrayList<>(labels));
    }

    private static String labelForOperation(LeagueOperation operation, String monthlyLabel, String seasonLabel) {
        switch (operation) {
            case ADD_MONTHLY:
            case REMOVE_MONTHLY:
                return monthlyLabel;
            case ADD_SEASON:
            case REMOVE_SEASON:
                return seasonLabel;
            default:
                return null;
        }
    }
}

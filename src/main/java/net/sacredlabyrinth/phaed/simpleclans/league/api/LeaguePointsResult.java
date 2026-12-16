package net.sacredlabyrinth.phaed.simpleclans.league.api;

import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePointEntry;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class LeaguePointsResult {

    private final LeaguePointsStatus status;
    private final List<LeaguePointEntry> entries;
    private final @Nullable String messageKey;

    private LeaguePointsResult(LeaguePointsStatus status, List<LeaguePointEntry> entries,
                               @Nullable String messageKey) {
        this.status = status;
        this.entries = Collections.unmodifiableList(new ArrayList<>(entries));
        this.messageKey = messageKey;
    }

    public static LeaguePointsResult applied(List<LeaguePointEntry> entries) {
        return new LeaguePointsResult(LeaguePointsStatus.APPLIED, entries, null);
    }

    public static LeaguePointsResult alreadyApplied(List<LeaguePointEntry> entries) {
        return new LeaguePointsResult(LeaguePointsStatus.ALREADY_APPLIED, entries, null);
    }

    public static LeaguePointsResult conflict(String messageKey) {
        return new LeaguePointsResult(LeaguePointsStatus.CONFLICT, Collections.emptyList(), messageKey);
    }

    public static LeaguePointsResult rejected(String messageKey) {
        return new LeaguePointsResult(LeaguePointsStatus.REJECTED, Collections.emptyList(), messageKey);
    }

    public static LeaguePointsResult transientFailure(String messageKey) {
        return new LeaguePointsResult(LeaguePointsStatus.TRANSIENT_FAILURE, Collections.emptyList(), messageKey);
    }

    public LeaguePointsStatus getStatus() {
        return status;
    }

    public List<LeaguePointEntry> getEntries() {
        return entries;
    }

    public @Nullable String getMessageKey() {
        return messageKey;
    }
}

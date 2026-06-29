package net.sacredlabyrinth.phaed.simpleclans.league;

import java.time.LocalDateTime;

public final class LeagueStanding {

    private final int position;
    private final long periodId;
    private final String clanTag;
    private final String clanNameSnapshot;
    private final int points;
    private final LocalDateTime tieBreakerAt;
    private final int entryCount;

    public LeagueStanding(int position, long periodId, String clanTag, String clanNameSnapshot,
                          int points, LocalDateTime tieBreakerAt, int entryCount) {
        this.position = position;
        this.periodId = periodId;
        this.clanTag = clanTag;
        this.clanNameSnapshot = clanNameSnapshot;
        this.points = points;
        this.tieBreakerAt = tieBreakerAt;
        this.entryCount = entryCount;
    }

    public int getPosition() {
        return position;
    }

    public long getPeriodId() {
        return periodId;
    }

    public String getClanTag() {
        return clanTag;
    }

    public String getClanNameSnapshot() {
        return clanNameSnapshot;
    }

    public int getPoints() {
        return points;
    }

    public LocalDateTime getTieBreakerAt() {
        return tieBreakerAt;
    }

    public int getEntryCount() {
        return entryCount;
    }
}

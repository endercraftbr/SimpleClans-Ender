package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;

import java.time.LocalDateTime;

public final class LeagueStanding {

    private final int position;
    private final long periodId;
    private final LeagueClanRef clan;
    private final String groupDisplayNameSnapshot;
    private final int points;
    private final LocalDateTime tieBreakerAt;
    private final int entryCount;

    public LeagueStanding(int position, long periodId, LeagueClanRef clan, String groupDisplayNameSnapshot,
                          int points, LocalDateTime tieBreakerAt, int entryCount) {
        this.position = position;
        this.periodId = periodId;
        this.clan = clan;
        this.groupDisplayNameSnapshot = groupDisplayNameSnapshot;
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

    public LeagueClanRef getClan() {
        return clan;
    }

    public String getGroupDisplayNameSnapshot() {
        return groupDisplayNameSnapshot;
    }

    public String getClanGroupId() {
        return clan.getGroupId();
    }

    public long getClanId() {
        return clan.getClanId();
    }

    public String getClanTag() {
        return clan.getClanTagSnapshot();
    }

    public String getClanNameSnapshot() {
        return clan.getClanNameSnapshot();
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

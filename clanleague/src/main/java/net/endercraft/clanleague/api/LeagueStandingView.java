package net.endercraft.clanleague.api;

import java.time.LocalDateTime;

public final class LeagueStandingView {

    private final int position;
    private final String groupId;
    private final long clanId;
    private final String clanTagSnapshot;
    private final String clanNameSnapshot;
    private final String groupDisplayNameSnapshot;
    private final int points;
    private final LocalDateTime tieBreakerAt;
    private final int entryCount;

    public LeagueStandingView(int position, String groupId, long clanId, String clanTagSnapshot,
                              String clanNameSnapshot, String groupDisplayNameSnapshot,
                              int points, LocalDateTime tieBreakerAt, int entryCount) {
        this.position = position;
        this.groupId = groupId;
        this.clanId = clanId;
        this.clanTagSnapshot = clanTagSnapshot;
        this.clanNameSnapshot = clanNameSnapshot;
        this.groupDisplayNameSnapshot = groupDisplayNameSnapshot;
        this.points = points;
        this.tieBreakerAt = tieBreakerAt;
        this.entryCount = entryCount;
    }

    public int getPosition() {
        return position;
    }

    public String getGroupId() {
        return groupId;
    }

    public long getClanId() {
        return clanId;
    }

    public String getClanTagSnapshot() {
        return clanTagSnapshot;
    }

    public String getClanNameSnapshot() {
        return clanNameSnapshot;
    }

    public String getGroupDisplayNameSnapshot() {
        return groupDisplayNameSnapshot;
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

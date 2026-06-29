package net.sacredlabyrinth.phaed.simpleclans.league;

import java.time.LocalDateTime;

public final class LeaguePointEntry {

    private final long id;
    private final long periodId;
    private final String clanTag;
    private final String clanNameSnapshot;
    private final int pointsDelta;
    private final String reason;
    private final LeagueOperation operation;
    private final LocalDateTime createdAt;
    private final String createdBy;
    private final String serverName;

    public LeaguePointEntry(long id, long periodId, String clanTag, String clanNameSnapshot,
                            int pointsDelta, String reason, LeagueOperation operation,
                            LocalDateTime createdAt, String createdBy, String serverName) {
        this.id = id;
        this.periodId = periodId;
        this.clanTag = clanTag;
        this.clanNameSnapshot = clanNameSnapshot;
        this.pointsDelta = pointsDelta;
        this.reason = reason;
        this.operation = operation;
        this.createdAt = createdAt;
        this.createdBy = createdBy;
        this.serverName = serverName;
    }

    public long getId() {
        return id;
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

    public int getPointsDelta() {
        return pointsDelta;
    }

    public String getReason() {
        return reason;
    }

    public LeagueOperation getOperation() {
        return operation;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public String getServerName() {
        return serverName;
    }
}

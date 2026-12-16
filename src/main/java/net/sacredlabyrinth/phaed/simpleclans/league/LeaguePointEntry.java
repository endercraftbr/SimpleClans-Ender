package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;

import java.time.LocalDateTime;

public final class LeaguePointEntry {

    private final long id;
    private final long periodId;
    private final LeagueClanRef clan;
    private final String groupDisplayNameSnapshot;
    private final int pointsDelta;
    private final String reason;
    private final LeagueOperation operation;
    private final LocalDateTime createdAt;
    private final String createdBy;
    private final String serverName;
    private final String operationKey;

    public LeaguePointEntry(long id, long periodId, LeagueClanRef clan, String groupDisplayNameSnapshot,
                            int pointsDelta, String reason, LeagueOperation operation,
                            LocalDateTime createdAt, String createdBy, String serverName, String operationKey) {
        this.id = id;
        this.periodId = periodId;
        this.clan = clan;
        this.groupDisplayNameSnapshot = groupDisplayNameSnapshot;
        this.pointsDelta = pointsDelta;
        this.reason = reason;
        this.operation = operation;
        this.createdAt = createdAt;
        this.createdBy = createdBy;
        this.serverName = serverName;
        this.operationKey = operationKey;
    }

    public long getId() {
        return id;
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

    public String getOperationKey() {
        return operationKey;
    }
}

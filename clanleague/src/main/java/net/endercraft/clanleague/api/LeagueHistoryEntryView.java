package net.endercraft.clanleague.api;

import java.time.LocalDateTime;

public final class LeagueHistoryEntryView {

    private final long id;
    private final int pointsDelta;
    private final String reason;
    private final String operation;
    private final LocalDateTime createdAt;
    private final String createdBy;
    private final String serverName;

    public LeagueHistoryEntryView(long id, int pointsDelta, String reason, String operation,
                                  LocalDateTime createdAt, String createdBy, String serverName) {
        this.id = id;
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

    public int getPointsDelta() {
        return pointsDelta;
    }

    public String getReason() {
        return reason;
    }

    public String getOperation() {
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

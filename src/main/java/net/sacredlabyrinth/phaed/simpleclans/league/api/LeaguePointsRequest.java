package net.sacredlabyrinth.phaed.simpleclans.league.api;

import net.sacredlabyrinth.phaed.simpleclans.league.LeagueScope;

public final class LeaguePointsRequest {

    private final LeagueClanRef clan;
    private final int pointsDelta;
    private final LeagueScope scope;
    private final String reason;
    private final String createdBy;
    private final String operationKey;

    public LeaguePointsRequest(LeagueClanRef clan, int pointsDelta, LeagueScope scope,
                               String reason, String createdBy, String operationKey) {
        if (clan == null) {
            throw new IllegalArgumentException("clan is required");
        }
        if (pointsDelta == 0) {
            throw new IllegalArgumentException("pointsDelta must not be zero");
        }
        if (scope == null) {
            throw new IllegalArgumentException("scope is required");
        }
        if (reason == null || reason.trim().isEmpty()) {
            throw new IllegalArgumentException("reason is required");
        }
        if (createdBy == null || createdBy.trim().isEmpty()) {
            throw new IllegalArgumentException("createdBy is required");
        }
        if (operationKey == null || operationKey.trim().isEmpty()) {
            throw new IllegalArgumentException("operationKey is required");
        }
        this.clan = clan;
        this.pointsDelta = pointsDelta;
        this.scope = scope;
        this.reason = reason.trim();
        this.createdBy = createdBy.trim();
        this.operationKey = operationKey.trim();
    }

    public LeagueClanRef getClan() {
        return clan;
    }

    public int getPointsDelta() {
        return pointsDelta;
    }

    public LeagueScope getScope() {
        return scope;
    }

    public String getReason() {
        return reason;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public String getOperationKey() {
        return operationKey;
    }
}

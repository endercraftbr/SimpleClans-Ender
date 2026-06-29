package net.sacredlabyrinth.phaed.simpleclans.league;

import java.time.LocalDateTime;
import java.util.UUID;

public final class LeagueRewardRun {

    private final long id;
    private final long periodId;
    private final int position;
    private final String clanTag;
    private final LeagueRewardTarget target;
    private final String recipientKey;
    private final UUID playerUuid;
    private final String playerName;
    private final String command;
    private final LeagueRewardRunStatus status;
    private final String successKey;
    private final String error;
    private final String serverName;
    private final LocalDateTime executedAt;

    public LeagueRewardRun(long id, long periodId, int position, String clanTag,
                           LeagueRewardTarget target, String recipientKey, UUID playerUuid,
                           String playerName, String command, LeagueRewardRunStatus status,
                           String successKey, String error, String serverName,
                           LocalDateTime executedAt) {
        this.id = id;
        this.periodId = periodId;
        this.position = position;
        this.clanTag = clanTag;
        this.target = target;
        this.recipientKey = recipientKey;
        this.playerUuid = playerUuid;
        this.playerName = playerName;
        this.command = command;
        this.status = status;
        this.successKey = successKey;
        this.error = error;
        this.serverName = serverName;
        this.executedAt = executedAt;
    }

    public long getId() {
        return id;
    }

    public long getPeriodId() {
        return periodId;
    }

    public int getPosition() {
        return position;
    }

    public String getClanTag() {
        return clanTag;
    }

    public LeagueRewardTarget getTarget() {
        return target;
    }

    public String getRecipientKey() {
        return recipientKey;
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public String getPlayerName() {
        return playerName;
    }

    public String getCommand() {
        return command;
    }

    public LeagueRewardRunStatus getStatus() {
        return status;
    }

    public String getSuccessKey() {
        return successKey;
    }

    public String getError() {
        return error;
    }

    public String getServerName() {
        return serverName;
    }

    public LocalDateTime getExecutedAt() {
        return executedAt;
    }
}

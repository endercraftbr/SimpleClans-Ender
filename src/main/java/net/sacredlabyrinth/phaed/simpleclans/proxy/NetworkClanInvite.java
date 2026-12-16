package net.sacredlabyrinth.phaed.simpleclans.proxy;

import java.util.UUID;

public final class NetworkClanInvite {

    private UUID requesterUuid;
    private String requesterName;
    private UUID targetUuid;
    private String targetName;
    private String clanTag;
    private String clanName;
    private String sourceServerId;
    private long expiresAt;

    public NetworkClanInvite(UUID requesterUuid, String requesterName, UUID targetUuid, String targetName,
                             String clanTag, String clanName, String sourceServerId, long expiresAt) {
        this.requesterUuid = requesterUuid;
        this.requesterName = requesterName;
        this.targetUuid = targetUuid;
        this.targetName = targetName;
        this.clanTag = clanTag;
        this.clanName = clanName;
        this.sourceServerId = sourceServerId;
        this.expiresAt = expiresAt;
    }

    public UUID getRequesterUuid() { return requesterUuid; }
    public String getRequesterName() { return requesterName; }
    public UUID getTargetUuid() { return targetUuid; }
    public String getTargetName() { return targetName; }
    public String getClanTag() { return clanTag; }
    public String getClanName() { return clanName; }
    public String getSourceServerId() { return sourceServerId; }
    public long getExpiresAt() { return expiresAt; }
}

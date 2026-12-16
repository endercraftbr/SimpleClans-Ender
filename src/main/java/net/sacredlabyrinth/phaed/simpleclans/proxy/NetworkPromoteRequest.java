package net.sacredlabyrinth.phaed.simpleclans.proxy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public final class NetworkPromoteRequest {

    private UUID requestId;
    private String ownerServerId;
    private String clanTag;
    private UUID requesterUuid;
    private String requesterName;
    private UUID targetUuid;
    private String targetName;
    private List<UUID> acceptorUuids;
    private List<String> acceptorNames;
    private String message;
    private long expiresAt;

    public NetworkPromoteRequest(String ownerServerId, String clanTag, UUID requesterUuid, String requesterName,
                                 UUID targetUuid, String targetName, List<UUID> acceptorUuids,
                                 List<String> acceptorNames, String message, long expiresAt) {
        this.ownerServerId = ownerServerId;
        this.requestId = UUID.randomUUID();
        this.clanTag = clanTag;
        this.requesterUuid = requesterUuid;
        this.requesterName = requesterName;
        this.targetUuid = targetUuid;
        this.targetName = targetName;
        this.acceptorUuids = new ArrayList<>(acceptorUuids);
        this.acceptorNames = new ArrayList<>(acceptorNames);
        this.message = message;
        this.expiresAt = expiresAt;
    }

    public String getOwnerServerId() { return ownerServerId; }
    public UUID getRequestId() { return requestId; }
    public String getClanTag() { return clanTag; }
    public UUID getRequesterUuid() { return requesterUuid; }
    public String getRequesterName() { return requesterName; }
    public UUID getTargetUuid() { return targetUuid; }
    public String getTargetName() { return targetName; }
    public List<UUID> getAcceptorUuids() { return Collections.unmodifiableList(acceptorUuids); }
    public List<String> getAcceptorNames() { return Collections.unmodifiableList(acceptorNames); }
    public String getMessage() { return message; }
    public long getExpiresAt() { return expiresAt; }
}

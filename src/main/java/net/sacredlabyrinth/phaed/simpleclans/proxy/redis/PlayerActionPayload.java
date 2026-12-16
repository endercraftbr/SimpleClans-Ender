package net.sacredlabyrinth.phaed.simpleclans.proxy.redis;

import net.sacredlabyrinth.phaed.simpleclans.proxy.NetworkActionStatus;

public final class PlayerActionPayload {

    public String correlationId;
    public String groupId;
    public String sourceServerId;
    public String targetServerId;
    public String targetUuid;
    public String targetName;
    public String permission;
    public NetworkActionStatus status;
    public long expiresAt;
}

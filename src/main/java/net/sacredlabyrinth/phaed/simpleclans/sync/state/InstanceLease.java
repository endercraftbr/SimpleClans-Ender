package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import java.util.Objects;

public final class InstanceLease {

    private final String serverId;
    private final String groupId;
    private final StateInstanceRole role;
    private final String buildFingerprint;
    private final int schemaVersion;
    private final String status;
    private final long timestamp;

    public InstanceLease(
            String serverId,
            String groupId,
            StateInstanceRole role,
            String buildFingerprint,
            int schemaVersion,
            String status,
            long timestamp) {
        if (serverId == null || serverId.trim().isEmpty()) {
            throw new IllegalArgumentException("serverId is required");
        }
        if (groupId == null || groupId.trim().isEmpty()) {
            throw new IllegalArgumentException("groupId is required");
        }
        if (role == null) {
            throw new IllegalArgumentException("role is required");
        }
        if (buildFingerprint == null || buildFingerprint.trim().isEmpty()) {
            throw new IllegalArgumentException("buildFingerprint is required");
        }
        if (status == null || status.trim().isEmpty()) {
            throw new IllegalArgumentException("status is required");
        }
        this.serverId = serverId;
        this.groupId = groupId;
        this.role = role;
        this.buildFingerprint = buildFingerprint;
        this.schemaVersion = schemaVersion;
        this.status = status;
        this.timestamp = timestamp;
    }

    public String getServerId() {
        return serverId;
    }

    public String getGroupId() {
        return groupId;
    }

    public StateInstanceRole getRole() {
        return role;
    }

    public String getBuildFingerprint() {
        return buildFingerprint;
    }

    public int getSchemaVersion() {
        return schemaVersion;
    }

    public String getStatus() {
        return status;
    }

    public long getTimestamp() {
        return timestamp;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof InstanceLease)) {
            return false;
        }
        InstanceLease that = (InstanceLease) other;
        return serverId.equals(that.serverId) && groupId.equals(that.groupId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(serverId, groupId);
    }

    @Override
    public String toString() {
        return "InstanceLease{serverId='" + serverId + "', groupId='" + groupId + "', role=" + role
                + ", status='" + status + "'}";
    }
}

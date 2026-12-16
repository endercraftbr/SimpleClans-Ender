package net.sacredlabyrinth.phaed.simpleclans.league.api;

import java.util.Objects;

public final class LeagueClanRef {

    private final String groupId;
    private final long clanId;
    private final String clanTagSnapshot;
    private final String clanNameSnapshot;

    public LeagueClanRef(String groupId, long clanId, String clanTagSnapshot, String clanNameSnapshot) {
        if (groupId == null || groupId.trim().isEmpty()) {
            throw new IllegalArgumentException("groupId is required");
        }
        if (clanId <= 0) {
            throw new IllegalArgumentException("clanId must be positive");
        }
        if (clanTagSnapshot == null) {
            throw new IllegalArgumentException("clanTagSnapshot is required");
        }
        if (clanNameSnapshot == null) {
            throw new IllegalArgumentException("clanNameSnapshot is required");
        }
        this.groupId = groupId.trim();
        this.clanId = clanId;
        this.clanTagSnapshot = clanTagSnapshot;
        this.clanNameSnapshot = clanNameSnapshot;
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

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof LeagueClanRef)) {
            return false;
        }
        LeagueClanRef ref = (LeagueClanRef) other;
        return clanId == ref.clanId && groupId.equals(ref.groupId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(groupId, clanId);
    }
}

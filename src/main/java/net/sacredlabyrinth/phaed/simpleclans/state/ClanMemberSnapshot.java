package net.sacredlabyrinth.phaed.simpleclans.state;

import java.util.Objects;
import java.util.UUID;

public final class ClanMemberSnapshot {

    private final UUID playerUuid;
    private final String name;
    private final boolean leader;
    private final boolean trusted;
    private final String rankId;
    private final long joinDate;
    private final String clanTag;

    public ClanMemberSnapshot(UUID playerUuid, String name, boolean leader, boolean trusted,
                              String rankId, long joinDate, String clanTag) {
        if (playerUuid == null) {
            throw new IllegalArgumentException("playerUuid is required");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        if (clanTag == null || clanTag.trim().isEmpty()) {
            throw new IllegalArgumentException("clanTag must not be blank");
        }
        this.playerUuid = playerUuid;
        this.name = name.trim();
        this.leader = leader;
        this.trusted = trusted;
        this.rankId = rankId == null ? "" : rankId;
        this.joinDate = joinDate;
        this.clanTag = clanTag.trim();
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public String getName() {
        return copy(name);
    }

    public boolean isLeader() {
        return leader;
    }

    public boolean isTrusted() {
        return trusted;
    }

    public String getRankId() {
        return copy(rankId);
    }

    public long getJoinDate() {
        return joinDate;
    }

    public String getClanTag() {
        return copy(clanTag);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ClanMemberSnapshot)) {
            return false;
        }
        ClanMemberSnapshot member = (ClanMemberSnapshot) other;
        return leader == member.leader
                && trusted == member.trusted
                && joinDate == member.joinDate
                && playerUuid.equals(member.playerUuid)
                && name.equals(member.name)
                && rankId.equals(member.rankId)
                && clanTag.equals(member.clanTag);
    }

    @Override
    public int hashCode() {
        return Objects.hash(playerUuid, name, leader, trusted, rankId, joinDate, clanTag);
    }

    private static String copy(String value) {
        return value == null ? null : new String(value);
    }
}

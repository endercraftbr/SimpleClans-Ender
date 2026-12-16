package net.sacredlabyrinth.phaed.simpleclans.state;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

public final class ClanStateMutations {

    private ClanStateMutations() {
    }

    public static final class CreateClanMutation {
        private final long clanId;
        private final String colorTag;
        private final String name;
        private final boolean verified;
        private final UUID leaderUuid;
        private final String leaderName;

        public CreateClanMutation(long clanId, @NotNull String colorTag, @NotNull String name,
                                    boolean verified, @NotNull UUID leaderUuid, @NotNull String leaderName) {
            this.clanId = clanId;
            this.colorTag = Objects.requireNonNull(colorTag, "colorTag");
            this.name = Objects.requireNonNull(name, "name");
            this.verified = verified;
            this.leaderUuid = Objects.requireNonNull(leaderUuid, "leaderUuid");
            this.leaderName = Objects.requireNonNull(leaderName, "leaderName");
        }

        public long getClanId() {
            return clanId;
        }

        public String getColorTag() {
            return colorTag;
        }

        public String getName() {
            return name;
        }

        public boolean isVerified() {
            return verified;
        }

        public UUID getLeaderUuid() {
            return leaderUuid;
        }

        public String getLeaderName() {
            return leaderName;
        }
    }

    public static final class DisbandClanMutation {
        private final long clanId;
        private final long expectedVersion;

        public DisbandClanMutation(long clanId, long expectedVersion) {
            this.clanId = clanId;
            this.expectedVersion = expectedVersion;
        }

        public long getClanId() {
            return clanId;
        }

        public long getExpectedVersion() {
            return expectedVersion;
        }
    }

    public static final class AddMemberMutation {
        private final long clanId;
        private final long expectedVersion;
        private final UUID playerUuid;
        private final String playerName;

        public AddMemberMutation(long clanId, long expectedVersion, @NotNull UUID playerUuid,
                                 @NotNull String playerName) {
            this.clanId = clanId;
            this.expectedVersion = expectedVersion;
            this.playerUuid = Objects.requireNonNull(playerUuid, "playerUuid");
            this.playerName = Objects.requireNonNull(playerName, "playerName");
        }

        public long getClanId() {
            return clanId;
        }

        public long getExpectedVersion() {
            return expectedVersion;
        }

        public UUID getPlayerUuid() {
            return playerUuid;
        }

        public String getPlayerName() {
            return playerName;
        }
    }

    public static final class RemoveMemberMutation {
        private final long clanId;
        private final long expectedVersion;
        private final UUID playerUuid;

        public RemoveMemberMutation(long clanId, long expectedVersion, @NotNull UUID playerUuid) {
            this.clanId = clanId;
            this.expectedVersion = expectedVersion;
            this.playerUuid = Objects.requireNonNull(playerUuid, "playerUuid");
        }

        public long getClanId() {
            return clanId;
        }

        public long getExpectedVersion() {
            return expectedVersion;
        }

        public UUID getPlayerUuid() {
            return playerUuid;
        }
    }

    public static final class PromoteMemberMutation {
        private final long clanId;
        private final long expectedVersion;
        private final UUID playerUuid;

        public PromoteMemberMutation(long clanId, long expectedVersion, @NotNull UUID playerUuid) {
            this.clanId = clanId;
            this.expectedVersion = expectedVersion;
            this.playerUuid = Objects.requireNonNull(playerUuid, "playerUuid");
        }

        public long getClanId() {
            return clanId;
        }

        public long getExpectedVersion() {
            return expectedVersion;
        }

        public UUID getPlayerUuid() {
            return playerUuid;
        }
    }

    public static final class DemoteMemberMutation {
        private final long clanId;
        private final long expectedVersion;
        private final UUID playerUuid;

        public DemoteMemberMutation(long clanId, long expectedVersion, @NotNull UUID playerUuid) {
            this.clanId = clanId;
            this.expectedVersion = expectedVersion;
            this.playerUuid = Objects.requireNonNull(playerUuid, "playerUuid");
        }

        public long getClanId() {
            return clanId;
        }

        public long getExpectedVersion() {
            return expectedVersion;
        }

        public UUID getPlayerUuid() {
            return playerUuid;
        }
    }

    public static final class SetTrustedMutation {
        private final long clanId;
        private final long expectedVersion;
        private final UUID playerUuid;
        private final boolean trusted;

        public SetTrustedMutation(long clanId, long expectedVersion, @NotNull UUID playerUuid, boolean trusted) {
            this.clanId = clanId;
            this.expectedVersion = expectedVersion;
            this.playerUuid = Objects.requireNonNull(playerUuid, "playerUuid");
            this.trusted = trusted;
        }

        public long getClanId() {
            return clanId;
        }

        public long getExpectedVersion() {
            return expectedVersion;
        }

        public UUID getPlayerUuid() {
            return playerUuid;
        }

        public boolean isTrusted() {
            return trusted;
        }
    }

    public static final class AssignRankMutation {
        private final long clanId;
        private final long expectedVersion;
        private final UUID playerUuid;
        private final @Nullable String rankId;

        public AssignRankMutation(long clanId, long expectedVersion, @NotNull UUID playerUuid,
                                  @Nullable String rankId) {
            this.clanId = clanId;
            this.expectedVersion = expectedVersion;
            this.playerUuid = Objects.requireNonNull(playerUuid, "playerUuid");
            this.rankId = rankId;
        }

        public long getClanId() {
            return clanId;
        }

        public long getExpectedVersion() {
            return expectedVersion;
        }

        public UUID getPlayerUuid() {
            return playerUuid;
        }

        public @Nullable String getRankId() {
            return rankId;
        }
    }

    public static final class UpdateClanMutation {
        private final long clanId;
        private final long expectedVersion;
        private final ClanStateSnapshot snapshot;

        public UpdateClanMutation(long clanId, long expectedVersion, @NotNull ClanStateSnapshot snapshot) {
            this.clanId = clanId;
            this.expectedVersion = expectedVersion;
            this.snapshot = Objects.requireNonNull(snapshot, "snapshot");
        }

        public long getClanId() {
            return clanId;
        }

        public long getExpectedVersion() {
            return expectedVersion;
        }

        public ClanStateSnapshot getSnapshot() {
            return snapshot;
        }
    }

    public static final class UpdatePlayerMutation {
        private final UUID playerUuid;
        private final long expectedVersion;
        private final PlayerStateSnapshot snapshot;

        public UpdatePlayerMutation(@NotNull UUID playerUuid, long expectedVersion,
                                    @NotNull PlayerStateSnapshot snapshot) {
            this.playerUuid = Objects.requireNonNull(playerUuid, "playerUuid");
            this.expectedVersion = expectedVersion;
            this.snapshot = Objects.requireNonNull(snapshot, "snapshot");
        }

        public UUID getPlayerUuid() {
            return playerUuid;
        }

        public long getExpectedVersion() {
            return expectedVersion;
        }

        public PlayerStateSnapshot getSnapshot() {
            return snapshot;
        }
    }
}

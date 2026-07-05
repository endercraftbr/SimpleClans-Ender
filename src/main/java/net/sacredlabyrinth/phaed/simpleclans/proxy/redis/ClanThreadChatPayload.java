package net.sacredlabyrinth.phaed.simpleclans.proxy.redis;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ClanThreadChatPayload {

    private Direction direction;
    private String clanTag;
    private String playerUuid;
    private String playerName;
    private String message;

    public ClanThreadChatPayload() {
    }

    public ClanThreadChatPayload(@NotNull Direction direction, @NotNull String clanTag,
                                 @NotNull String playerUuid, @NotNull String playerName,
                                 @NotNull String message) {
        this.direction = direction;
        this.clanTag = clanTag;
        this.playerUuid = playerUuid;
        this.playerName = playerName;
        this.message = message;
    }

    public @Nullable Direction getDirection() {
        return direction;
    }

    public @Nullable String getClanTag() {
        return clanTag;
    }

    public @Nullable String getPlayerUuid() {
        return playerUuid;
    }

    public @Nullable String getPlayerName() {
        return playerName;
    }

    public @Nullable String getMessage() {
        return message;
    }

    public enum Direction {
        MINECRAFT_TO_DISCORD,
        DISCORD_TO_MINECRAFT
    }
}

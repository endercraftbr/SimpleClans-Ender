package net.sacredlabyrinth.phaed.simpleclans.proxy.redis;

import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class RedisSyncMessage {

    public static final String VERSION = "v1";

    private String version;
    private RedisSyncMessageType type;
    private String sourceServerId;
    private String eventId;
    private long createdAt;
    private String clanTag;
    private String previousClanTag;
    private String playerUuid;
    private String playerName;
    private String periodSlug;
    private String clanGroupId;
    private long clanId;
    private String payload;

    public RedisSyncMessage() {
    }

    public RedisSyncMessage(RedisSyncMessageType type, String sourceServerId) {
        this.version = VERSION;
        this.type = type;
        this.sourceServerId = sourceServerId;
        this.eventId = UUID.randomUUID().toString();
        this.createdAt = System.currentTimeMillis();
    }

    public boolean isSupportedVersion() {
        return VERSION.equals(version);
    }

    public boolean isSelfEvent(String localServerId) {
        return sourceServerId != null && sourceServerId.equals(localServerId);
    }

    public String getVersion() {
        return version;
    }

    public RedisSyncMessageType getType() {
        return type;
    }

    public String getSourceServerId() {
        return sourceServerId;
    }

    public String getEventId() {
        return eventId;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public @Nullable String getClanTag() {
        return clanTag;
    }

    public RedisSyncMessage setClanTag(String clanTag) {
        this.clanTag = clanTag;
        return this;
    }

    public @Nullable String getPreviousClanTag() {
        return previousClanTag;
    }

    public RedisSyncMessage setPreviousClanTag(String previousClanTag) {
        this.previousClanTag = previousClanTag;
        return this;
    }

    public @Nullable String getPlayerUuid() {
        return playerUuid;
    }

    public RedisSyncMessage setPlayerUuid(String playerUuid) {
        this.playerUuid = playerUuid;
        return this;
    }

    public @Nullable String getPlayerName() {
        return playerName;
    }

    public RedisSyncMessage setPlayerName(String playerName) {
        this.playerName = playerName;
        return this;
    }

    public @Nullable String getPeriodSlug() {
        return periodSlug;
    }

    public RedisSyncMessage setPeriodSlug(String periodSlug) {
        this.periodSlug = periodSlug;
        return this;
    }

    public @Nullable String getClanGroupId() {
        return clanGroupId;
    }

    public RedisSyncMessage setClanGroupId(String clanGroupId) {
        this.clanGroupId = clanGroupId;
        return this;
    }

    public long getClanId() {
        return clanId;
    }

    public RedisSyncMessage setClanId(long clanId) {
        this.clanId = clanId;
        return this;
    }

    public @Nullable String getPayload() {
        return payload;
    }

    public RedisSyncMessage setPayload(String payload) {
        this.payload = payload;
        return this;
    }
}

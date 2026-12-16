package net.sacredlabyrinth.phaed.simpleclans.state;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;

import java.util.Objects;
import java.util.UUID;

public final class PlayerStateSnapshot {

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private final UUID uuid;
    private final String name;
    private final boolean friendlyFire;
    private final int neutralKills;
    private final int rivalKills;
    private final int civilianKills;
    private final int allyKills;
    private final int deaths;
    private final long lastSeen;
    private final String packedPastClans;
    private final String resignTimesJson;
    private final String flags;
    private final String locale;
    private final boolean allyChatMute;
    private final boolean clanChatMute;
    private final long stateVersion;

    public PlayerStateSnapshot(UUID uuid, String name, boolean friendlyFire,
                               int neutralKills, int rivalKills, int civilianKills, int allyKills,
                               int deaths, long lastSeen, String packedPastClans, String resignTimesJson,
                               String flags, String locale, boolean allyChatMute, boolean clanChatMute,
                               long stateVersion) {
        if (uuid == null) {
            throw new IllegalArgumentException("uuid is required");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        if (stateVersion < 0) {
            throw new IllegalArgumentException("stateVersion must not be negative");
        }
        this.uuid = uuid;
        this.name = name.trim();
        this.friendlyFire = friendlyFire;
        this.neutralKills = neutralKills;
        this.rivalKills = rivalKills;
        this.civilianKills = civilianKills;
        this.allyKills = allyKills;
        this.deaths = deaths;
        this.lastSeen = lastSeen;
        this.packedPastClans = packedPastClans == null ? "" : packedPastClans;
        this.resignTimesJson = resignTimesJson == null ? "" : resignTimesJson;
        this.flags = flags == null ? "" : flags;
        this.locale = locale;
        this.allyChatMute = allyChatMute;
        this.clanChatMute = clanChatMute;
        this.stateVersion = stateVersion;
    }

    public UUID getUuid() {
        return uuid;
    }

    public String getName() {
        return copy(name);
    }

    public boolean isFriendlyFire() {
        return friendlyFire;
    }

    public int getNeutralKills() {
        return neutralKills;
    }

    public int getRivalKills() {
        return rivalKills;
    }

    public int getCivilianKills() {
        return civilianKills;
    }

    public int getAllyKills() {
        return allyKills;
    }

    public int getDeaths() {
        return deaths;
    }

    public long getLastSeen() {
        return lastSeen;
    }

    public String getPackedPastClans() {
        return copy(packedPastClans);
    }

    public String getResignTimesJson() {
        return copy(resignTimesJson);
    }

    public String getFlags() {
        return copy(flags);
    }

    public String getLocale() {
        return copy(locale);
    }

    public boolean isAllyChatMute() {
        return allyChatMute;
    }

    public boolean isClanChatMute() {
        return clanChatMute;
    }

    public long getStateVersion() {
        return stateVersion;
    }

    public static String toJson(PlayerStateSnapshot snapshot) {
        if (snapshot == null) {
            throw new IllegalArgumentException("snapshot is required");
        }
        return GSON.toJson(snapshot);
    }

    public static PlayerStateSnapshot fromJson(String json) {
        if (json == null || json.trim().isEmpty()) {
            throw new IllegalArgumentException("json must not be blank");
        }
        try {
            Wire wire = GSON.fromJson(json, Wire.class);
            if (wire == null || wire.uuid == null) {
                throw new IllegalArgumentException("json is missing required fields");
            }
            return new PlayerStateSnapshot(
                    wire.uuid,
                    wire.name,
                    wire.friendlyFire,
                    wire.neutralKills,
                    wire.rivalKills,
                    wire.civilianKills,
                    wire.allyKills,
                    wire.deaths,
                    wire.lastSeen,
                    wire.packedPastClans,
                    wire.resignTimesJson,
                    wire.flags,
                    wire.locale,
                    wire.allyChatMute,
                    wire.clanChatMute,
                    wire.stateVersion
            );
        } catch (JsonSyntaxException ex) {
            throw new IllegalArgumentException("invalid json", ex);
        }
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof PlayerStateSnapshot)) {
            return false;
        }
        PlayerStateSnapshot snapshot = (PlayerStateSnapshot) other;
        return friendlyFire == snapshot.friendlyFire
                && neutralKills == snapshot.neutralKills
                && rivalKills == snapshot.rivalKills
                && civilianKills == snapshot.civilianKills
                && allyKills == snapshot.allyKills
                && deaths == snapshot.deaths
                && lastSeen == snapshot.lastSeen
                && allyChatMute == snapshot.allyChatMute
                && clanChatMute == snapshot.clanChatMute
                && stateVersion == snapshot.stateVersion
                && uuid.equals(snapshot.uuid)
                && name.equals(snapshot.name)
                && packedPastClans.equals(snapshot.packedPastClans)
                && resignTimesJson.equals(snapshot.resignTimesJson)
                && flags.equals(snapshot.flags)
                && Objects.equals(locale, snapshot.locale);
    }

    @Override
    public int hashCode() {
        return Objects.hash(uuid, name, friendlyFire, neutralKills, rivalKills, civilianKills, allyKills,
                deaths, lastSeen, packedPastClans, resignTimesJson, flags, locale, allyChatMute, clanChatMute,
                stateVersion);
    }

    private static String copy(String value) {
        return value == null ? null : new String(value);
    }

    private static final class Wire {
        private UUID uuid;
        private String name;
        private boolean friendlyFire;
        private int neutralKills;
        private int rivalKills;
        private int civilianKills;
        private int allyKills;
        private int deaths;
        private long lastSeen;
        private String packedPastClans;
        private String resignTimesJson;
        private String flags;
        private String locale;
        private boolean allyChatMute;
        private boolean clanChatMute;
        private long stateVersion;
    }
}

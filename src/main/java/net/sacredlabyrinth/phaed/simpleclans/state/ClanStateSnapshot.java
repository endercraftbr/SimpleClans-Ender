package net.sacredlabyrinth.phaed.simpleclans.state;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class ClanStateSnapshot {

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private final long clanId;
    private final boolean verified;
    private final String tag;
    private final String colorTag;
    private final String name;
    private final String description;
    private final boolean friendlyFire;
    private final long founded;
    private final long lastUsed;
    private final String packedAllies;
    private final String packedRivals;
    private final String packedBb;
    private final String flags;
    private final boolean feeEnabled;
    private final double feeValue;
    private final String ranksJson;
    private final String bannerYaml;
    private final long stateVersion;
    private final List<ClanMemberSnapshot> roster;

    public ClanStateSnapshot(long clanId, boolean verified, String tag, String colorTag, String name,
                             String description, boolean friendlyFire, long founded, long lastUsed,
                             String packedAllies, String packedRivals, String packedBb, String flags,
                             boolean feeEnabled, double feeValue, String ranksJson, String bannerYaml,
                             long stateVersion, List<ClanMemberSnapshot> roster) {
        if (clanId <= 0) {
            throw new IllegalArgumentException("clanId must be positive");
        }
        if (tag == null || tag.trim().isEmpty()) {
            throw new IllegalArgumentException("tag must not be blank");
        }
        if (colorTag == null) {
            throw new IllegalArgumentException("colorTag is required");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        if (stateVersion < 0) {
            throw new IllegalArgumentException("stateVersion must not be negative");
        }
        if (roster == null) {
            throw new IllegalArgumentException("roster is required");
        }
        this.clanId = clanId;
        this.verified = verified;
        this.tag = tag.trim();
        this.colorTag = colorTag;
        this.name = name.trim();
        this.description = description == null ? "" : description;
        this.friendlyFire = friendlyFire;
        this.founded = founded;
        this.lastUsed = lastUsed;
        this.packedAllies = packedAllies == null ? "" : packedAllies;
        this.packedRivals = packedRivals == null ? "" : packedRivals;
        this.packedBb = packedBb == null ? "" : packedBb;
        this.flags = flags == null ? "" : flags;
        this.feeEnabled = feeEnabled;
        this.feeValue = feeValue;
        this.ranksJson = ranksJson == null ? "" : ranksJson;
        this.bannerYaml = bannerYaml;
        this.stateVersion = stateVersion;
        this.roster = Collections.unmodifiableList(new ArrayList<>(roster));
    }

    public long getClanId() {
        return clanId;
    }

    public boolean isVerified() {
        return verified;
    }

    public String getTag() {
        return copy(tag);
    }

    public String getColorTag() {
        return copy(colorTag);
    }

    public String getName() {
        return copy(name);
    }

    public String getDescription() {
        return copy(description);
    }

    public boolean isFriendlyFire() {
        return friendlyFire;
    }

    public long getFounded() {
        return founded;
    }

    public long getLastUsed() {
        return lastUsed;
    }

    public String getPackedAllies() {
        return copy(packedAllies);
    }

    public String getPackedRivals() {
        return copy(packedRivals);
    }

    public String getPackedBb() {
        return copy(packedBb);
    }

    public String getFlags() {
        return copy(flags);
    }

    public boolean isFeeEnabled() {
        return feeEnabled;
    }

    public double getFeeValue() {
        return feeValue;
    }

    public String getRanksJson() {
        return copy(ranksJson);
    }

    public String getBannerYaml() {
        return copy(bannerYaml);
    }

    public long getStateVersion() {
        return stateVersion;
    }

    public List<ClanMemberSnapshot> getRoster() {
        return roster;
    }

    public static String toJson(ClanStateSnapshot snapshot) {
        if (snapshot == null) {
            throw new IllegalArgumentException("snapshot is required");
        }
        return GSON.toJson(snapshot);
    }

    public static ClanStateSnapshot fromJson(String json) {
        if (json == null || json.trim().isEmpty()) {
            throw new IllegalArgumentException("json must not be blank");
        }
        try {
            Wire wire = GSON.fromJson(json, Wire.class);
            if (wire == null) {
                throw new IllegalArgumentException("json is missing required fields");
            }
            return new ClanStateSnapshot(
                    wire.clanId,
                    wire.verified,
                    wire.tag,
                    wire.colorTag,
                    wire.name,
                    wire.description,
                    wire.friendlyFire,
                    wire.founded,
                    wire.lastUsed,
                    wire.packedAllies,
                    wire.packedRivals,
                    wire.packedBb,
                    wire.flags,
                    wire.feeEnabled,
                    wire.feeValue,
                    wire.ranksJson,
                    wire.bannerYaml,
                    wire.stateVersion,
                    wire.roster == null ? Collections.<ClanMemberSnapshot>emptyList() : wire.roster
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
        if (!(other instanceof ClanStateSnapshot)) {
            return false;
        }
        ClanStateSnapshot snapshot = (ClanStateSnapshot) other;
        return clanId == snapshot.clanId
                && verified == snapshot.verified
                && friendlyFire == snapshot.friendlyFire
                && founded == snapshot.founded
                && lastUsed == snapshot.lastUsed
                && feeEnabled == snapshot.feeEnabled
                && Double.compare(snapshot.feeValue, feeValue) == 0
                && stateVersion == snapshot.stateVersion
                && tag.equals(snapshot.tag)
                && colorTag.equals(snapshot.colorTag)
                && name.equals(snapshot.name)
                && description.equals(snapshot.description)
                && packedAllies.equals(snapshot.packedAllies)
                && packedRivals.equals(snapshot.packedRivals)
                && packedBb.equals(snapshot.packedBb)
                && flags.equals(snapshot.flags)
                && ranksJson.equals(snapshot.ranksJson)
                && Objects.equals(bannerYaml, snapshot.bannerYaml)
                && roster.equals(snapshot.roster);
    }

    @Override
    public int hashCode() {
        return Objects.hash(clanId, verified, tag, colorTag, name, description, friendlyFire, founded, lastUsed,
                packedAllies, packedRivals, packedBb, flags, feeEnabled, feeValue, ranksJson, bannerYaml,
                stateVersion, roster);
    }

    private static String copy(String value) {
        return value == null ? null : new String(value);
    }

    private static final class Wire {
        private long clanId;
        private boolean verified;
        private String tag;
        private String colorTag;
        private String name;
        private String description;
        private boolean friendlyFire;
        private long founded;
        private long lastUsed;
        private String packedAllies;
        private String packedRivals;
        private String packedBb;
        private String flags;
        private boolean feeEnabled;
        private double feeValue;
        private String ranksJson;
        private String bannerYaml;
        private long stateVersion;
        private List<ClanMemberSnapshot> roster;
    }
}

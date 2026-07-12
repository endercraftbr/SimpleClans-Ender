package net.endercraft.clanleague.redis;

public final class LeagueInvalidateEvent {

    public enum Kind {
        POINTS,
        PERIOD
    }

    private final Kind kind;
    private final String periodSlug;
    private final String groupId;
    private final Long clanId;

    public LeagueInvalidateEvent(Kind kind, String periodSlug, String groupId, Long clanId) {
        this.kind = kind;
        this.periodSlug = periodSlug;
        this.groupId = groupId;
        this.clanId = clanId;
    }

    public Kind getKind() {
        return kind;
    }

    public String getPeriodSlug() {
        return periodSlug;
    }

    public String getGroupId() {
        return groupId;
    }

    public Long getClanId() {
        return clanId;
    }

    public static String encode(LeagueInvalidateEvent event) {
        StringBuilder builder = new StringBuilder();
        builder.append(event.kind.name());
        builder.append('|').append(safe(event.periodSlug));
        if (event.kind == Kind.POINTS) {
            builder.append('|').append(safe(event.groupId));
            builder.append('|').append(event.clanId == null ? "" : event.clanId);
        }
        return builder.toString();
    }

    public static LeagueInvalidateEvent decode(String payload) {
        if (payload == null || payload.trim().isEmpty()) {
            throw new IllegalArgumentException("empty payload");
        }
        String[] parts = payload.split("\\|", -1);
        Kind kind = Kind.valueOf(parts[0]);
        String periodSlug = emptyToNull(parts.length > 1 ? parts[1] : null);
        if (kind == Kind.PERIOD) {
            return new LeagueInvalidateEvent(kind, periodSlug, null, null);
        }
        String groupId = emptyToNull(parts.length > 2 ? parts[2] : null);
        Long clanId = null;
        if (parts.length > 3 && !parts[3].isEmpty()) {
            clanId = Long.valueOf(parts[3]);
        }
        return new LeagueInvalidateEvent(kind, periodSlug, groupId, clanId);
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }
}

package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import java.util.regex.Pattern;

public final class RedisStateKeys {

    private static final String PREFIX = "simpleclans:state:v3";
    private static final Pattern SAFE_SEGMENT = Pattern.compile("^[a-zA-Z0-9._-]+$");
    private static final Pattern SAFE_EVENT_ID = Pattern.compile("^[a-fA-F0-9-]{36}$");

    private RedisStateKeys() {
    }

    public static String eventsStream(String groupId) {
        return PREFIX + ":" + escapeGroupId(groupId) + ":events";
    }

    public static String instanceIndex(String groupId) {
        return PREFIX + ":" + escapeGroupId(groupId) + ":instances";
    }

    public static String instanceLease(String groupId, String serverId) {
        return PREFIX + ":" + escapeGroupId(groupId) + ":instances:" + escapeServerId(serverId);
    }

    public static String writeLock(String groupId, String aggregateType, String aggregateId) {
        return PREFIX + ":" + escapeGroupId(groupId) + ":locks:"
                + escapeAggregateType(aggregateType) + ":" + escapeAggregateId(aggregateId);
    }

    public static String writeLock(String groupId, net.sacredlabyrinth.phaed.simpleclans.state.StateAggregateType aggregateType,
            String aggregateId) {
        return writeLock(groupId, aggregateType.name(), aggregateId);
    }

    public static String acks(String groupId, String eventId) {
        return PREFIX + ":" + escapeGroupId(groupId) + ":acks:" + escapeEventId(eventId);
    }

    public static String observers(String groupId, String aggregateType, String aggregateId) {
        return PREFIX + ":" + escapeGroupId(groupId) + ":observers:"
                + escapeAggregateType(aggregateType) + ":" + escapeAggregateId(aggregateId);
    }

    public static String observers(String groupId, net.sacredlabyrinth.phaed.simpleclans.state.StateAggregateType aggregateType,
            String aggregateId) {
        return observers(groupId, aggregateType.name(), aggregateId);
    }

    public static String released(String groupId, String aggregateType, String aggregateId) {
        return PREFIX + ":" + escapeGroupId(groupId) + ":released:"
                + escapeAggregateType(aggregateType) + ":" + escapeAggregateId(aggregateId);
    }

    public static String released(String groupId, net.sacredlabyrinth.phaed.simpleclans.state.StateAggregateType aggregateType,
            String aggregateId) {
        return released(groupId, aggregateType.name(), aggregateId);
    }

    public static String fence(String groupId, String aggregateType, String aggregateId) {
        return PREFIX + ":" + escapeGroupId(groupId) + ":fence:"
                + escapeAggregateType(aggregateType) + ":" + escapeAggregateId(aggregateId);
    }

    public static String fence(String groupId, net.sacredlabyrinth.phaed.simpleclans.state.StateAggregateType aggregateType,
            String aggregateId) {
        return fence(groupId, aggregateType.name(), aggregateId);
    }

    public static String escapeGroupId(String groupId) {
        return escapeSegment(groupId, "groupId");
    }

    public static String escapeServerId(String serverId) {
        return escapeSegment(serverId, "serverId");
    }

    public static String escapeAggregateType(String aggregateType) {
        return escapeSegment(aggregateType, "aggregateType");
    }

    public static String escapeAggregateId(String aggregateId) {
        return escapeSegment(aggregateId, "aggregateId");
    }

    public static String escapeEventId(String eventId) {
        if (eventId == null || eventId.trim().isEmpty()) {
            throw new IllegalArgumentException("eventId is required");
        }
        String normalized = eventId.trim();
        if (!SAFE_EVENT_ID.matcher(normalized).matches()) {
            throw new IllegalArgumentException("eventId contains invalid characters: " + eventId);
        }
        return normalized.toLowerCase(java.util.Locale.ROOT);
    }

    private static String escapeSegment(String value, String label) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(label + " is required");
        }
        String normalized = value.trim();
        if (!SAFE_SEGMENT.matcher(normalized).matches()) {
            throw new IllegalArgumentException(label + " contains invalid characters: " + value);
        }
        return normalized;
    }
}

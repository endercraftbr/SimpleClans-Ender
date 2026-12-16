package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;

import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregateType;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEventType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

final class StateEventCodec {

    private static final Gson GSON = new GsonBuilder().create();

    private StateEventCodec() {
    }

    static Map<String, String> encode(StateEvent event) {
        Map<String, String> fields = new HashMap<>();
        fields.put("eventId", event.getEventId().toString());
        fields.put("groupId", event.getGroupId());
        fields.put("aggregateType", event.getAggregate().getType().name());
        fields.put("aggregateId", event.getAggregate().getId());
        fields.put("stateVersion", Long.toString(event.getStateVersion()));
        fields.put("type", event.getType().name());
        fields.put("payloadJson", event.getPayloadJson());
        fields.put("createdAtEpochMillis", Long.toString(event.getCreatedAtEpochMillis()));
        fields.put("schemaVersion", Integer.toString(StateEvent.SCHEMA_VERSION));
        return fields;
    }

    static StateEvent decode(Map<String, String> fields) {
        if (fields == null || fields.isEmpty()) {
            throw new JsonSyntaxException("empty stream entry");
        }
        UUID eventId = UUID.fromString(required(fields, "eventId"));
        String groupId = required(fields, "groupId");
        StateAggregateType aggregateType = StateAggregateType.valueOf(required(fields, "aggregateType"));
        String aggregateId = required(fields, "aggregateId");
        long stateVersion = Long.parseLong(required(fields, "stateVersion"));
        StateEventType type = StateEventType.valueOf(required(fields, "type"));
        String payloadJson = fields.getOrDefault("payloadJson", "");
        long createdAt = Long.parseLong(required(fields, "createdAtEpochMillis"));
        int schemaVersion = Integer.parseInt(fields.getOrDefault("schemaVersion", "0"));
        if (schemaVersion != StateEvent.SCHEMA_VERSION) {
            throw new JsonSyntaxException("unsupported schema version: " + schemaVersion);
        }
        StateAggregate aggregate = new StateAggregate(aggregateType, aggregateId);
        return new StateEvent(eventId, groupId, aggregate, stateVersion, type, payloadJson, createdAt);
    }

    static String encodeLease(InstanceLease lease) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("serverId", lease.getServerId());
        payload.put("groupId", lease.getGroupId());
        payload.put("role", lease.getRole().name());
        payload.put("buildFingerprint", lease.getBuildFingerprint());
        payload.put("schemaVersion", lease.getSchemaVersion());
        payload.put("status", lease.getStatus());
        payload.put("timestamp", lease.getTimestamp());
        return GSON.toJson(payload);
    }

    static InstanceLease decodeLease(String json) {
        @SuppressWarnings("unchecked")
        Map<String, Object> payload = GSON.fromJson(json, Map.class);
        return new InstanceLease(
                stringValue(payload, "serverId"),
                stringValue(payload, "groupId"),
                StateInstanceRole.valueOf(stringValue(payload, "role")),
                stringValue(payload, "buildFingerprint"),
                numberValue(payload, "schemaVersion").intValue(),
                stringValue(payload, "status"),
                numberValue(payload, "timestamp").longValue());
    }

    private static String required(Map<String, String> fields, String key) {
        String value = fields.get(key);
        if (value == null || value.isEmpty()) {
            throw new JsonSyntaxException("missing field: " + key);
        }
        return value;
    }

    private static String stringValue(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value == null) {
            throw new JsonSyntaxException("missing field: " + key);
        }
        return String.valueOf(value);
    }

    private static Number numberValue(Map<String, Object> payload, String key) {
        Object value = payload.get(key);
        if (value instanceof Number) {
            return (Number) value;
        }
        throw new JsonSyntaxException("missing numeric field: " + key);
    }
}

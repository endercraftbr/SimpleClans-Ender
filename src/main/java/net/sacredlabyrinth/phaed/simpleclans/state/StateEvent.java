package net.sacredlabyrinth.phaed.simpleclans.state;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonSyntaxException;

import java.util.Objects;
import java.util.UUID;

public final class StateEvent {

    public static final int SCHEMA_VERSION = 1;

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private final UUID eventId;
    private final String groupId;
    private final StateAggregate aggregate;
    private final long stateVersion;
    private final StateEventType type;
    private final String payloadJson;
    private final long createdAtEpochMillis;

    public StateEvent(UUID eventId, String groupId, StateAggregate aggregate, long stateVersion,
                      StateEventType type, String payloadJson, long createdAtEpochMillis) {
        if (eventId == null) {
            throw new IllegalArgumentException("eventId is required");
        }
        if (groupId == null || groupId.trim().isEmpty()) {
            throw new IllegalArgumentException("groupId must not be blank");
        }
        if (aggregate == null) {
            throw new IllegalArgumentException("aggregate is required");
        }
        if (type == null) {
            throw new IllegalArgumentException("type is required");
        }
        if ((type == StateEventType.SNAPSHOT || type == StateEventType.RELEASE) && stateVersion <= 0) {
            throw new IllegalArgumentException("stateVersion must be positive for " + type);
        }
        this.eventId = eventId;
        this.groupId = groupId.trim();
        this.aggregate = aggregate;
        this.stateVersion = stateVersion;
        this.type = type;
        this.payloadJson = payloadJson == null ? "" : payloadJson;
        this.createdAtEpochMillis = createdAtEpochMillis;
    }

    public UUID getEventId() {
        return eventId;
    }

    public String getGroupId() {
        return groupId;
    }

    public StateAggregate getAggregate() {
        return aggregate;
    }

    public long getStateVersion() {
        return stateVersion;
    }

    public StateEventType getType() {
        return type;
    }

    public String getPayloadJson() {
        return payloadJson == null ? null : new String(payloadJson);
    }

    public long getCreatedAtEpochMillis() {
        return createdAtEpochMillis;
    }

    public static String toJson(StateEvent event) {
        if (event == null) {
            throw new IllegalArgumentException("event is required");
        }
        return GSON.toJson(Wire.from(event));
    }

    public static StateEvent fromJson(String json) {
        if (json == null || json.trim().isEmpty()) {
            throw new IllegalArgumentException("json must not be blank");
        }
        try {
            Wire wire = GSON.fromJson(json, Wire.class);
            if (wire == null) {
                throw new IllegalArgumentException("json is missing required fields");
            }
            if (wire.schemaVersion != SCHEMA_VERSION) {
                throw new IllegalArgumentException("unsupported schema version: " + wire.schemaVersion);
            }
            if (wire.eventId == null) {
                throw new IllegalArgumentException("eventId is required");
            }
            if (wire.aggregate == null || wire.aggregate.type == null) {
                throw new IllegalArgumentException("aggregate is required");
            }
            if (wire.type == null) {
                throw new IllegalArgumentException("type is required");
            }
            StateAggregate aggregate = new StateAggregate(wire.aggregate.type, wire.aggregate.id);
            return new StateEvent(
                    wire.eventId,
                    wire.groupId,
                    aggregate,
                    wire.stateVersion,
                    wire.type,
                    wire.payloadJson,
                    wire.createdAtEpochMillis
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
        if (!(other instanceof StateEvent)) {
            return false;
        }
        StateEvent event = (StateEvent) other;
        return stateVersion == event.stateVersion
                && createdAtEpochMillis == event.createdAtEpochMillis
                && eventId.equals(event.eventId)
                && groupId.equals(event.groupId)
                && aggregate.equals(event.aggregate)
                && type == event.type
                && payloadJson.equals(event.payloadJson);
    }

    @Override
    public int hashCode() {
        return Objects.hash(eventId, groupId, aggregate, stateVersion, type, payloadJson, createdAtEpochMillis);
    }

    private static final class Wire {
        private int schemaVersion = SCHEMA_VERSION;
        private UUID eventId;
        private String groupId;
        private AggregateWire aggregate;
        private long stateVersion;
        private StateEventType type;
        private String payloadJson;
        private long createdAtEpochMillis;

        private static Wire from(StateEvent event) {
            Wire wire = new Wire();
            wire.schemaVersion = SCHEMA_VERSION;
            wire.eventId = event.eventId;
            wire.groupId = event.groupId;
            wire.aggregate = AggregateWire.from(event.aggregate);
            wire.stateVersion = event.stateVersion;
            wire.type = event.type;
            wire.payloadJson = event.payloadJson;
            wire.createdAtEpochMillis = event.createdAtEpochMillis;
            return wire;
        }
    }

    private static final class AggregateWire {
        private StateAggregateType type;
        private String id;

        private static AggregateWire from(StateAggregate aggregate) {
            AggregateWire wire = new AggregateWire();
            wire.type = aggregate.getType();
            wire.id = aggregate.getId();
            return wire;
        }
    }
}

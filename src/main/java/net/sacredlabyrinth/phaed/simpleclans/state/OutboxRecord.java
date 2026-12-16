package net.sacredlabyrinth.phaed.simpleclans.state;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

public final class OutboxRecord {

    private final UUID eventId;
    private final String groupId;
    private final StateAggregateType aggregateType;
    private final String aggregateId;
    private final long stateVersion;
    private final StateEventType eventType;
    private final int schemaVersion;
    private final String payload;
    private final long createdAt;
    private final Long publishedAt;
    private final String streamId;
    private final int attempts;
    private final String lastError;

    public OutboxRecord(
            @NotNull UUID eventId,
            @NotNull String groupId,
            @NotNull StateAggregateType aggregateType,
            @NotNull String aggregateId,
            long stateVersion,
            @NotNull StateEventType eventType,
            int schemaVersion,
            @NotNull String payload,
            long createdAt,
            @Nullable Long publishedAt,
            @Nullable String streamId,
            int attempts,
            @Nullable String lastError) {
        this.eventId = Objects.requireNonNull(eventId, "eventId");
        this.groupId = Objects.requireNonNull(groupId, "groupId");
        this.aggregateType = Objects.requireNonNull(aggregateType, "aggregateType");
        this.aggregateId = Objects.requireNonNull(aggregateId, "aggregateId");
        this.stateVersion = stateVersion;
        this.eventType = Objects.requireNonNull(eventType, "eventType");
        this.schemaVersion = schemaVersion;
        this.payload = Objects.requireNonNull(payload, "payload");
        this.createdAt = createdAt;
        this.publishedAt = publishedAt;
        this.streamId = streamId;
        this.attempts = attempts;
        this.lastError = lastError;
    }

    public UUID getEventId() {
        return eventId;
    }

    public String getGroupId() {
        return groupId;
    }

    public StateAggregateType getAggregateType() {
        return aggregateType;
    }

    public String getAggregateId() {
        return aggregateId;
    }

    public long getStateVersion() {
        return stateVersion;
    }

    public StateEventType getEventType() {
        return eventType;
    }

    public int getSchemaVersion() {
        return schemaVersion;
    }

    public String getPayload() {
        return payload;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public Long getPublishedAt() {
        return publishedAt;
    }

    public String getStreamId() {
        return streamId;
    }

    public int getAttempts() {
        return attempts;
    }

    public String getLastError() {
        return lastError;
    }

    public StateEvent toStateEvent() {
        StateAggregate aggregate = aggregateType == StateAggregateType.CLAN
                ? StateAggregate.clan(Long.parseLong(aggregateId))
                : StateAggregate.player(UUID.fromString(aggregateId));
        return new StateEvent(
                eventId,
                groupId,
                aggregate,
                stateVersion,
                eventType,
                payload,
                createdAt);
    }
}

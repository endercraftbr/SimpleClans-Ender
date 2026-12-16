package net.sacredlabyrinth.phaed.simpleclans.state;

import java.util.Objects;
import java.util.UUID;

public final class StateAggregate {

    private final StateAggregateType type;
    private final String id;

    public StateAggregate(StateAggregateType type, String id) {
        if (type == null) {
            throw new IllegalArgumentException("type is required");
        }
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        this.type = type;
        this.id = id.trim();
    }

    public static StateAggregate clan(long clanId) {
        if (clanId <= 0) {
            throw new IllegalArgumentException("clanId must be positive");
        }
        return new StateAggregate(StateAggregateType.CLAN, Long.toString(clanId));
    }

    public static StateAggregate player(UUID uuid) {
        if (uuid == null) {
            throw new IllegalArgumentException("uuid is required");
        }
        return new StateAggregate(StateAggregateType.PLAYER, uuid.toString());
    }

    public static StateAggregate clan(String groupId, long clanId) {
        if (groupId == null || groupId.trim().isEmpty()) {
            throw new IllegalArgumentException("groupId must not be blank");
        }
        return clan(clanId);
    }

    public StateAggregateType getType() {
        return type;
    }

    public String getId() {
        return id;
    }

    public String getAggregateId() {
        return id;
    }

    public long getClanId() {
        if (type != StateAggregateType.CLAN) {
            throw new IllegalStateException("Not a clan aggregate");
        }
        return Long.parseLong(id);
    }

    public UUID getPlayerUuid() {
        if (type != StateAggregateType.PLAYER) {
            throw new IllegalStateException("Not a player aggregate");
        }
        return UUID.fromString(id);
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof StateAggregate)) {
            return false;
        }
        StateAggregate aggregate = (StateAggregate) other;
        return type == aggregate.type && id.equals(aggregate.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, id);
    }

    @Override
    public String toString() {
        return "StateAggregate{type=" + type + ", id='" + id + "'}";
    }
}

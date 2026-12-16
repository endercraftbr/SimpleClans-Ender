package net.sacredlabyrinth.phaed.simpleclans.state;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

public final class StateCommit {

    private final StateMutationStatus status;
    private final UUID eventId;
    private final long newVersion;
    private final StateAggregate aggregate;
    private final String payloadJson;

    private StateCommit(
            @NotNull StateMutationStatus status,
            @Nullable UUID eventId,
            long newVersion,
            @NotNull StateAggregate aggregate,
            @Nullable String payloadJson) {
        this.status = Objects.requireNonNull(status, "status");
        this.eventId = eventId;
        this.newVersion = newVersion;
        this.aggregate = Objects.requireNonNull(aggregate, "aggregate");
        this.payloadJson = payloadJson;
    }

    public static StateCommit applied(
            @NotNull UUID eventId,
            long newVersion,
            @NotNull StateAggregate aggregate,
            @Nullable String payloadJson) {
        return new StateCommit(StateMutationStatus.APPLIED, eventId, newVersion, aggregate, payloadJson);
    }

    public static StateCommit rejected(@NotNull StateAggregate aggregate, long currentVersion) {
        return new StateCommit(StateMutationStatus.REJECTED, null, currentVersion, aggregate, null);
    }

    public StateMutationStatus getStatus() {
        return status;
    }

    public UUID getEventId() {
        return eventId;
    }

    public long getNewVersion() {
        return newVersion;
    }

    public StateAggregate getAggregate() {
        return aggregate;
    }

    public String getPayloadJson() {
        return payloadJson;
    }

    public boolean isApplied() {
        return status == StateMutationStatus.APPLIED;
    }
}

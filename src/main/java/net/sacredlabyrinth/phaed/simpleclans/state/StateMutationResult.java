package net.sacredlabyrinth.phaed.simpleclans.state;

import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;

public final class StateMutationResult {

    private final StateMutationStatus status;
    private final @Nullable String errorMessage;
    private final @Nullable Long committedVersion;
    private final @Nullable UUID eventId;

    private StateMutationResult(StateMutationStatus status, @Nullable String errorMessage,
                                @Nullable Long committedVersion, @Nullable UUID eventId) {
        if (status == null) {
            throw new IllegalArgumentException("status is required");
        }
        this.status = status;
        this.errorMessage = errorMessage;
        this.committedVersion = committedVersion;
        this.eventId = eventId;
    }

    public static StateMutationResult applied(UUID eventId, long committedVersion) {
        if (eventId == null) {
            throw new IllegalArgumentException("eventId is required");
        }
        if (committedVersion <= 0) {
            throw new IllegalArgumentException("committedVersion must be positive");
        }
        return new StateMutationResult(StateMutationStatus.APPLIED, null, committedVersion, eventId);
    }

    public static StateMutationResult rejected(@Nullable String errorMessage) {
        return new StateMutationResult(StateMutationStatus.REJECTED, errorMessage, null, null);
    }

    public static StateMutationResult unavailable(@Nullable String errorMessage) {
        return new StateMutationResult(StateMutationStatus.UNAVAILABLE, errorMessage, null, null);
    }

    public static StateMutationResult committedNotConverged(UUID eventId, long committedVersion,
                                                            @Nullable String errorMessage) {
        if (eventId == null) {
            throw new IllegalArgumentException("eventId is required");
        }
        if (committedVersion <= 0) {
            throw new IllegalArgumentException("committedVersion must be positive");
        }
        return new StateMutationResult(StateMutationStatus.COMMITTED_NOT_CONVERGED, errorMessage,
                committedVersion, eventId);
    }

    public StateMutationStatus getStatus() {
        return status;
    }

    public @Nullable String getErrorMessage() {
        return errorMessage == null ? null : new String(errorMessage);
    }

    public @Nullable Long getCommittedVersion() {
        return committedVersion;
    }

    public @Nullable UUID getEventId() {
        return eventId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof StateMutationResult)) {
            return false;
        }
        StateMutationResult result = (StateMutationResult) other;
        return status == result.status
                && Objects.equals(errorMessage, result.errorMessage)
                && Objects.equals(committedVersion, result.committedVersion)
                && Objects.equals(eventId, result.eventId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(status, errorMessage, committedVersion, eventId);
    }
}

package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.StateMutationStatus;

import java.util.UUID;

public final class BarrierResult {

    private final boolean success;
    private final StateMutationStatus status;
    private final UUID fenceEventId;
    private final UUID snapshotEventId;
    private final String errorMessage;

    private BarrierResult(
            boolean success,
            StateMutationStatus status,
            UUID fenceEventId,
            UUID snapshotEventId,
            String errorMessage) {
        this.success = success;
        this.status = status;
        this.fenceEventId = fenceEventId;
        this.snapshotEventId = snapshotEventId;
        this.errorMessage = errorMessage;
    }

    public static BarrierResult applied(UUID fenceEventId, UUID snapshotEventId) {
        return new BarrierResult(true, StateMutationStatus.APPLIED, fenceEventId, snapshotEventId, null);
    }

    public static BarrierResult rejected(String errorMessage) {
        return new BarrierResult(false, StateMutationStatus.REJECTED, null, null, errorMessage);
    }

    public static BarrierResult unavailable(String errorMessage) {
        return new BarrierResult(false, StateMutationStatus.UNAVAILABLE, null, null, errorMessage);
    }

    public static BarrierResult committedNotConverged(UUID fenceEventId, UUID snapshotEventId, String errorMessage) {
        return new BarrierResult(false, StateMutationStatus.COMMITTED_NOT_CONVERGED,
                fenceEventId, snapshotEventId, errorMessage);
    }

    public boolean isSuccess() {
        return success;
    }

    public StateMutationStatus getStatus() {
        return status;
    }

    public UUID getFenceEventId() {
        return fenceEventId;
    }

    public UUID getSnapshotEventId() {
        return snapshotEventId;
    }

    public String getErrorMessage() {
        return errorMessage;
    }
}

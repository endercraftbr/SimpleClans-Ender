package net.sacredlabyrinth.phaed.simpleclans.state;

import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

public final class PlayerStateCommand {

    public enum Operation {
        INSERT,
        UPDATE,
        DELETE
    }

    private final Operation operation;
    private final long expectedVersion;
    private final UUID uuid;
    private final PlayerStateSnapshot snapshot;

    private PlayerStateCommand(
            @NotNull Operation operation,
            long expectedVersion,
            @NotNull UUID uuid,
            PlayerStateSnapshot snapshot) {
        this.operation = Objects.requireNonNull(operation, "operation");
        this.expectedVersion = expectedVersion;
        this.uuid = Objects.requireNonNull(uuid, "uuid");
        this.snapshot = snapshot;
        if (operation != Operation.DELETE && snapshot == null) {
            throw new IllegalArgumentException("snapshot is required for insert/update");
        }
        if (operation != Operation.DELETE && !snapshot.getUuid().equals(uuid)) {
            throw new IllegalArgumentException("snapshot uuid must match command uuid");
        }
    }

    public static PlayerStateCommand insert(@NotNull PlayerStateSnapshot snapshot) {
        return new PlayerStateCommand(Operation.INSERT, 0L, snapshot.getUuid(), snapshot);
    }

    public static PlayerStateCommand update(@NotNull PlayerStateSnapshot snapshot, long expectedVersion) {
        return new PlayerStateCommand(Operation.UPDATE, expectedVersion, snapshot.getUuid(), snapshot);
    }

    public static PlayerStateCommand delete(@NotNull UUID uuid, long expectedVersion) {
        return new PlayerStateCommand(Operation.DELETE, expectedVersion, uuid, null);
    }

    public Operation getOperation() {
        return operation;
    }

    public long getExpectedVersion() {
        return expectedVersion;
    }

    public UUID getUuid() {
        return uuid;
    }

    public PlayerStateSnapshot getSnapshot() {
        return snapshot;
    }
}

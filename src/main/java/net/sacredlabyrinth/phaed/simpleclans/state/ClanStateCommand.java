package net.sacredlabyrinth.phaed.simpleclans.state;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;

public final class ClanStateCommand {

    public enum Operation {
        INSERT,
        UPDATE,
        DELETE
    }

    private final Operation operation;
    private final long expectedVersion;
    private final long clanId;
    private final ClanStateSnapshot snapshot;

    private ClanStateCommand(
            @NotNull Operation operation,
            long expectedVersion,
            long clanId,
            @Nullable ClanStateSnapshot snapshot) {
        this.operation = Objects.requireNonNull(operation, "operation");
        this.expectedVersion = expectedVersion;
        this.clanId = clanId;
        this.snapshot = snapshot;
        if (operation == Operation.DELETE && clanId <= 0) {
            throw new IllegalArgumentException("clanId is required for delete");
        }
        if (operation != Operation.DELETE && snapshot == null) {
            throw new IllegalArgumentException("snapshot is required for insert/update");
        }
        if (operation != Operation.DELETE && snapshot.getClanId() != clanId) {
            throw new IllegalArgumentException("snapshot clanId must match command clanId");
        }
    }

    public static ClanStateCommand insert(@NotNull ClanStateSnapshot snapshot) {
        return new ClanStateCommand(Operation.INSERT, 0L, snapshot.getClanId(), snapshot);
    }

    public static ClanStateCommand update(@NotNull ClanStateSnapshot snapshot, long expectedVersion) {
        return new ClanStateCommand(Operation.UPDATE, expectedVersion, snapshot.getClanId(), snapshot);
    }

    public static ClanStateCommand delete(long clanId, long expectedVersion) {
        return new ClanStateCommand(Operation.DELETE, expectedVersion, clanId, null);
    }

    public Operation getOperation() {
        return operation;
    }

    public long getExpectedVersion() {
        return expectedVersion;
    }

    public long getClanId() {
        return clanId;
    }

    public ClanStateSnapshot getSnapshot() {
        return snapshot;
    }
}

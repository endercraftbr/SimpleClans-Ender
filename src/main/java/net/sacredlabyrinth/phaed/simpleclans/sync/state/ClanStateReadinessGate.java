package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class ClanStateReadinessGate {

    public enum ReadinessStatus {
        READY,
        FENCED,
        RECOVERING,
        INCOMPATIBLE
    }

    private final Map<StateAggregate, AggregateState> states = new ConcurrentHashMap<>();

    public ReadinessStatus status(StateAggregate aggregate) {
        return stateOf(aggregate).status;
    }

    public long appliedVersion(StateAggregate aggregate) {
        return stateOf(aggregate).appliedVersion;
    }

    public boolean requireReadable(StateAggregate aggregate) {
        ReadinessStatus status = status(aggregate);
        return status == ReadinessStatus.READY;
    }

    public boolean requireWritable(StateAggregate aggregate) {
        ReadinessStatus status = status(aggregate);
        return status == ReadinessStatus.READY;
    }

    public void requireReadableOrThrow(StateAggregate aggregate) {
        ReadinessStatus status = status(aggregate);
        if (status != ReadinessStatus.READY) {
            throw new ClanStateNotReadableException(aggregate, status);
        }
    }

    public void requireWritableOrThrow(StateAggregate aggregate) {
        ReadinessStatus status = status(aggregate);
        if (status != ReadinessStatus.READY) {
            throw new ClanStateNotWritableException(aggregate, status);
        }
    }

    public void onFence(StateAggregate aggregate, long version) {
        AggregateState state = stateOf(aggregate);
        state.status = ReadinessStatus.FENCED;
        state.fencedVersion = Math.max(state.fencedVersion, version);
        if (version > 0) {
            state.appliedVersion = version - 1;
        }
    }

    public void onSnapshotApplied(StateAggregate aggregate, long version) {
        AggregateState state = stateOf(aggregate);
        if (version > state.appliedVersion) {
            state.appliedVersion = version;
        }
        if (state.status == ReadinessStatus.FENCED) {
            state.status = ReadinessStatus.RECOVERING;
        }
    }

    public boolean onRelease(StateAggregate aggregate, long version) {
        AggregateState state = stateOf(aggregate);
        if (state.appliedVersion < version) {
            return false;
        }
        state.status = ReadinessStatus.READY;
        state.fencedVersion = 0L;
        return true;
    }

    public void markRecovering(StateAggregate aggregate) {
        stateOf(aggregate).status = ReadinessStatus.RECOVERING;
    }

    public void markIncompatible(StateAggregate aggregate) {
        stateOf(aggregate).status = ReadinessStatus.INCOMPATIBLE;
    }

    public void markReady(StateAggregate aggregate, long appliedVersion) {
        AggregateState state = stateOf(aggregate);
        state.status = ReadinessStatus.READY;
        state.appliedVersion = appliedVersion;
        state.fencedVersion = 0L;
    }

    public Map<StateAggregate, ReadinessStatus> snapshotStatuses() {
        Map<StateAggregate, ReadinessStatus> snapshot = new ConcurrentHashMap<>();
        for (Map.Entry<StateAggregate, AggregateState> entry : states.entrySet()) {
            snapshot.put(entry.getKey(), entry.getValue().status);
        }
        return snapshot;
    }

    private AggregateState stateOf(StateAggregate aggregate) {
        return states.computeIfAbsent(aggregate, ignored -> new AggregateState());
    }

    private static final class AggregateState {
        private ReadinessStatus status = ReadinessStatus.READY;
        private long appliedVersion;
        private long fencedVersion;
    }
}

package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;

public class ClanStateNotReadableException extends RuntimeException {

    private final StateAggregate aggregate;
    private final ClanStateReadinessGate.ReadinessStatus status;

    public ClanStateNotReadableException(StateAggregate aggregate, ClanStateReadinessGate.ReadinessStatus status) {
        super("Aggregate " + aggregate + " is not readable (" + status + ")");
        this.aggregate = aggregate;
        this.status = status;
    }

    public StateAggregate getAggregate() {
        return aggregate;
    }

    public ClanStateReadinessGate.ReadinessStatus getStatus() {
        return status;
    }
}

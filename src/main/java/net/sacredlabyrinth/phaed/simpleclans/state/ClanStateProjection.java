package net.sacredlabyrinth.phaed.simpleclans.state;

public interface ClanStateProjection {

    long versionOf(StateAggregate aggregate);

    void replace(ClanStateSnapshot snapshot);

    void replace(PlayerStateSnapshot snapshot);

    void delete(StateAggregate aggregate, long version);
}

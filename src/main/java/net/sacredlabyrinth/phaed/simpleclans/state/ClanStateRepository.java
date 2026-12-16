package net.sacredlabyrinth.phaed.simpleclans.state;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ClanStateRepository {

    StateCommit mutateClan(ClanStateCommand command) throws SQLException;

    List<StateCommit> mutateClans(List<ClanStateCommand> commands) throws SQLException;

    StateCommit mutatePlayer(PlayerStateCommand command) throws SQLException;

    Optional<ClanStateSnapshot> loadClan(long clanId) throws SQLException;

    Optional<PlayerStateSnapshot> loadPlayer(UUID uuid) throws SQLException;

    List<ClanStateSnapshot> loadAllClans() throws SQLException;

    List<PlayerStateSnapshot> loadAllPlayers() throws SQLException;

    List<OutboxRecord> findUnpublished(int limit) throws SQLException;

    void markPublished(UUID eventId, String streamId) throws SQLException;

    void markPublishFailure(UUID eventId, String error) throws SQLException;
}

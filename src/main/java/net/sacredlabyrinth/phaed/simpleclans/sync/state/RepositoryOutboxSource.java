package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateRepository;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.OutboxRecord;
import net.sacredlabyrinth.phaed.simpleclans.state.PlayerStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregateType;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

final class RepositoryOutboxSource implements OutboxSource {

    private final ClanStateRepository repository;

    RepositoryOutboxSource(ClanStateRepository repository) {
        this.repository = repository;
    }

    @Override
    public List<OutboxRecord> findUnpublished(int limit) throws Exception {
        try {
            return repository.findUnpublished(limit);
        } catch (SQLException ex) {
            throw new Exception(ex.getMessage(), ex);
        }
    }

    @Override
    public void markPublished(UUID eventId, String streamId) throws Exception {
        try {
            repository.markPublished(eventId, streamId);
        } catch (SQLException ex) {
            throw new Exception(ex.getMessage(), ex);
        }
    }

    @Override
    public void markPublishFailure(UUID eventId, String error) throws Exception {
        try {
            repository.markPublishFailure(eventId, error);
        } catch (SQLException ex) {
            throw new Exception(ex.getMessage(), ex);
        }
    }

    Optional<ClanStateSnapshot> loadClan(long clanId) throws SQLException {
        return repository.loadClan(clanId);
    }

    Optional<PlayerStateSnapshot> loadPlayer(UUID uuid) throws SQLException {
        return repository.loadPlayer(uuid);
    }

    List<ClanStateSnapshot> loadAllClans() throws SQLException {
        return repository.loadAllClans();
    }

    List<PlayerStateSnapshot> loadAllPlayers() throws SQLException {
        return repository.loadAllPlayers();
    }

    long reloadAggregate(StateAggregate aggregate) throws SQLException {
        if (aggregate.getType() == StateAggregateType.CLAN) {
            return repository.loadClan(aggregate.getClanId())
                    .map(ClanStateSnapshot::getStateVersion)
                    .orElse(0L);
        }
        return repository.loadPlayer(aggregate.getPlayerUuid())
                .map(PlayerStateSnapshot::getStateVersion)
                .orElse(0L);
    }
}

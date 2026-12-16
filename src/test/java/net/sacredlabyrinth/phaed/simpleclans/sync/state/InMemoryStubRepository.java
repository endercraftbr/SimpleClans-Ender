package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateCommand;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateRepository;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.OutboxRecord;
import net.sacredlabyrinth.phaed.simpleclans.state.PlayerStateCommand;
import net.sacredlabyrinth.phaed.simpleclans.state.PlayerStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.StateCommit;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

final class InMemoryStubRepository implements ClanStateRepository {

    @Override
    public StateCommit mutateClan(ClanStateCommand command) {
        return StateCommit.rejected(
                net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate.clan(1L), 0L);
    }

    @Override
    public List<StateCommit> mutateClans(List<ClanStateCommand> commands) {
        return Collections.emptyList();
    }

    @Override
    public StateCommit mutatePlayer(PlayerStateCommand command) {
        return StateCommit.rejected(
                net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate.player(UUID.randomUUID()), 0L);
    }

    @Override
    public Optional<ClanStateSnapshot> loadClan(long clanId) {
        return Optional.empty();
    }

    @Override
    public Optional<PlayerStateSnapshot> loadPlayer(UUID uuid) {
        return Optional.empty();
    }

    @Override
    public List<ClanStateSnapshot> loadAllClans() {
        return Collections.emptyList();
    }

    @Override
    public List<PlayerStateSnapshot> loadAllPlayers() {
        return Collections.emptyList();
    }

    @Override
    public List<OutboxRecord> findUnpublished(int limit) {
        return Collections.emptyList();
    }

    @Override
    public void markPublished(UUID eventId, String streamId) {
    }

    @Override
    public void markPublishFailure(UUID eventId, String error) {
    }
}

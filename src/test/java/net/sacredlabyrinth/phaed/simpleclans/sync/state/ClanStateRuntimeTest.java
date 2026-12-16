package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateRepository;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanMemberSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateCommand;
import net.sacredlabyrinth.phaed.simpleclans.state.PlayerStateCommand;
import net.sacredlabyrinth.phaed.simpleclans.state.PlayerStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.StateCommit;
import net.sacredlabyrinth.phaed.simpleclans.state.OutboxRecord;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClanStateRuntimeTest {

    private static final String GROUP = "survival";
    private static final String SERVER = "srv-a";

    @BeforeEach
    @AfterEach
    void reset() {
        InMemoryClanStateTransport.resetAllHubs();
    }

    @Test
    void bootstrapMarksVersionsAndBecomesActive() throws Exception {
        InMemoryClanStateTransport transport = new InMemoryClanStateTransport(GROUP, SERVER);
        StubRepository repository = new StubRepository();
        repository.clans.add(sampleClan(1L, 3L));
        repository.players.add(samplePlayer(UUID.randomUUID(), 2L));

        ClanStateRuntime runtime = runtime(transport, repository);
        runtime.start();

        assertEquals(ClanStateRuntime.BootstrapPhase.ACTIVE, runtime.getPhase());
        assertTrue(runtime.isServingReads());
        assertEquals(3L, runtime.getReadinessGate().appliedVersion(
                net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate.clan(1L)));
        runtime.stop();
    }

    @Test
    void failsWhenGroupIdMissing() {
        StubRepository repository = new StubRepository();
        ClanStateRuntime runtime = new ClanStateRuntime(
                "",
                SERVER,
                "1.0",
                1,
                true,
                repository,
                new InMemoryClanStateTransport(GROUP, SERVER),
                new net.sacredlabyrinth.phaed.simpleclans.state.BukkitClanStateProjection(
                        new net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager()),
                Runnable::run,
                Executors.newSingleThreadExecutor(),
                Duration.ofSeconds(30));
        try {
            runtime.start();
        } catch (IllegalStateException ex) {
            assertEquals(ClanStateRuntime.BootstrapPhase.FAILED, runtime.getPhase());
            return;
        }
        throw new AssertionError("expected bootstrap failure");
    }

    private static ClanStateRuntime runtime(InMemoryClanStateTransport transport, StubRepository repository) {
        return new ClanStateRuntime(
                GROUP,
                SERVER,
                "test-build",
                1,
                true,
                repository,
                transport,
                new net.sacredlabyrinth.phaed.simpleclans.state.BukkitClanStateProjection(
                        new net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager()),
                Runnable::run,
                Executors.newSingleThreadExecutor(),
                Duration.ofSeconds(30));
    }

    private static ClanStateSnapshot sampleClan(long clanId, long version) {
        return new ClanStateSnapshot(
                clanId,
                true,
                "TAG",
                "[TAG]",
                "Name",
                "",
                false,
                1L,
                1L,
                "",
                "",
                "",
                "",
                false,
                0.0,
                "",
                null,
                version,
                Collections.singletonList(new ClanMemberSnapshot(
                        UUID.randomUUID(), "Leader", true, true, "", 1L, "TAG")));
    }

    private static PlayerStateSnapshot samplePlayer(UUID uuid, long version) {
        return new PlayerStateSnapshot(
                uuid, "Player", false, 0, 0, 0, 0, 0, 1L, "", "", "", null, false, false, version);
    }

    static final class StubRepository implements ClanStateRepository {
        private final List<ClanStateSnapshot> clans = new java.util.ArrayList<>();
        private final List<PlayerStateSnapshot> players = new java.util.ArrayList<>();

        @Override
        public StateCommit mutateClan(ClanStateCommand command) {
            return StateCommit.rejected(net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate.clan(1L), 0L);
        }

        @Override
        public List<StateCommit> mutateClans(List<ClanStateCommand> commands) {
            return Collections.emptyList();
        }

        @Override
        public StateCommit mutatePlayer(PlayerStateCommand command) {
            return StateCommit.rejected(net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate.player(
                    UUID.randomUUID()), 0L);
        }

        @Override
        public Optional<ClanStateSnapshot> loadClan(long clanId) {
            return clans.stream().filter(c -> c.getClanId() == clanId).findFirst();
        }

        @Override
        public Optional<PlayerStateSnapshot> loadPlayer(UUID uuid) {
            return players.stream().filter(p -> p.getUuid().equals(uuid)).findFirst();
        }

        @Override
        public List<ClanStateSnapshot> loadAllClans() {
            return clans;
        }

        @Override
        public List<PlayerStateSnapshot> loadAllPlayers() {
            return players;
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
}

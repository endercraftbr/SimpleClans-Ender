package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import net.sacredlabyrinth.phaed.simpleclans.state.ClanMemberSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.sync.state.InMemoryClanStateTransport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class ConsistentRemoteClanSnapshotLoaderTest {

    private InMemoryClanStateTransport transport;

    @BeforeEach
    @AfterEach
    void reset() {
        InMemoryClanStateTransport.resetAllHubs();
        transport = new InMemoryClanStateTransport("survival", "events-1");
    }

    @Test
    void rejectsSnapshotOlderThanReleasedVersion() throws Exception {
        StateAggregate aggregate = StateAggregate.clan(5L);
        transport.publish(new net.sacredlabyrinth.phaed.simpleclans.state.StateEvent(
                UUID.randomUUID(),
                "survival",
                aggregate,
                2L,
                net.sacredlabyrinth.phaed.simpleclans.state.StateEventType.RELEASE,
                "",
                System.currentTimeMillis())).get();

        RemoteClanSnapshotSource source = (groupId, clanId) ->
                CompletableFuture.completedFuture(snapshot(clanId, 1L));
        ConsistentRemoteClanSnapshotLoader loader = new ConsistentRemoteClanSnapshotLoader(source, transport);

        assertNull(loader.loadConsistent("survival", 5L).toCompletableFuture().get(2, TimeUnit.SECONDS));
    }

    @Test
    void returnsSnapshotWhenConsistent() throws Exception {
        RemoteClanSnapshotSource source = (groupId, clanId) ->
                CompletableFuture.completedFuture(snapshot(clanId, 3L));
        ConsistentRemoteClanSnapshotLoader loader = new ConsistentRemoteClanSnapshotLoader(source, transport);

        ClanStateSnapshot loaded = loader.loadConsistent("survival", 5L)
                .toCompletableFuture()
                .get(2, TimeUnit.SECONDS);
        assertEquals(3L, loaded.getStateVersion());
    }

    private static ClanStateSnapshot snapshot(long clanId, long version) {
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
}

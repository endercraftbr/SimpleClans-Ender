package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanMemberSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEventType;
import net.sacredlabyrinth.phaed.simpleclans.sync.state.InMemoryClanStateTransport;
import org.bukkit.OfflinePlayer;
import org.bukkit.Server;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EventRuntimeImmediateConsistencyTest {

    private MockedStatic<SimpleClans> simpleClansStatic;
    private ActiveClanMirrorRegistry registry;
    private EventClanStateObserver observer;
    private InMemoryClanStateTransport transport;

    @BeforeEach
    void setUp() throws Exception {
        SimpleClans plugin = mock(SimpleClans.class);
        Server server = mock(Server.class);
        OfflinePlayer offline = mock(OfflinePlayer.class);
        when(plugin.getServer()).thenReturn(server);
        when(server.getPlayer(any(UUID.class))).thenReturn(null);
        when(server.getOfflinePlayer(any(UUID.class))).thenReturn(offline);
        when(offline.getName()).thenReturn("Tester");
        simpleClansStatic = Mockito.mockStatic(SimpleClans.class);
        simpleClansStatic.when(SimpleClans::getInstance).thenReturn(plugin);
        ClanManager manager = new ClanManager();
        registry = new ActiveClanMirrorRegistry(manager);
        transport = new InMemoryClanStateTransport("survival", "events-1");
        RemoteClanSnapshotSource source = (groupId, clanId) ->
                CompletableFuture.completedFuture(snapshot(clanId, 1L));
        observer = new EventClanStateObserver(
                "survival",
                "events-1",
                "test",
                1,
                transport,
                source,
                registry,
                Runnable::run);
        observer.start();
    }

    @AfterEach
    void tearDown() {
        observer.close();
        simpleClansStatic.close();
        InMemoryClanStateTransport.resetAllHubs();
    }

    @Test
    void fenceBlocksReadableMirrorUntilSnapshotAndRelease() throws Exception {
        UUID consumer = UUID.randomUUID();
        observer.observeAndLoad("survival", 7L, consumer).toCompletableFuture().get(2, TimeUnit.SECONDS);
        assertTrue(registry.isReadable("survival", 7L));

        StateAggregate aggregate = StateAggregate.clan(7L);
        transport.publish(new StateEvent(
                UUID.randomUUID(),
                "survival",
                aggregate,
                2L,
                StateEventType.FENCE,
                "",
                System.currentTimeMillis())).get();
        observer.onStateEvent(new StateEvent(
                UUID.randomUUID(),
                "survival",
                aggregate,
                2L,
                StateEventType.FENCE,
                "",
                System.currentTimeMillis()));
        assertFalse(registry.isReadable("survival", 7L));

        ClanStateSnapshot updated = snapshot(7L, 2L);
        observer.onStateEvent(new StateEvent(
                UUID.randomUUID(),
                "survival",
                aggregate,
                2L,
                StateEventType.SNAPSHOT,
                ClanStateSnapshot.toJson(updated),
                System.currentTimeMillis()));
        observer.onStateEvent(new StateEvent(
                UUID.randomUUID(),
                "survival",
                aggregate,
                2L,
                StateEventType.RELEASE,
                "",
                System.currentTimeMillis()));
        assertTrue(registry.isReadable("survival", 7L));
        observer.release("survival", 7L, consumer);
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

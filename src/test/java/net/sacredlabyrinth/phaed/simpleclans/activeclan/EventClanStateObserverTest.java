package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanMemberSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateSnapshot;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EventClanStateObserverTest {

    private MockedStatic<SimpleClans> simpleClansStatic;
    private ActiveClanMirrorRegistry registry;
    private EventClanStateObserver observer;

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
        net.sacredlabyrinth.phaed.simpleclans.sync.state.InMemoryClanStateTransport transport =
                new net.sacredlabyrinth.phaed.simpleclans.sync.state.InMemoryClanStateTransport("survival", "events-1");
        RemoteClanSnapshotSource source = (groupId, clanId) ->
                CompletableFuture.completedFuture(sampleSnapshot(clanId));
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
        net.sacredlabyrinth.phaed.simpleclans.sync.state.InMemoryClanStateTransport.resetAllHubs();
    }

    @Test
    void observeAndLoadMaterializesMirror() throws Exception {
        UUID consumer = UUID.randomUUID();
        ClanStateSnapshot snapshot = observer.observeAndLoad("survival", 9L, consumer)
                .toCompletableFuture()
                .get(2, TimeUnit.SECONDS);
        assertNotNull(snapshot);
        assertTrue(registry.isReadable("survival", 9L));
        observer.release("survival", 9L, consumer);
    }

    @Test
    void releaseStopsObservationWhenLastConsumerLeaves() throws Exception {
        UUID consumer = UUID.randomUUID();
        observer.observeAndLoad("survival", 9L, consumer).toCompletableFuture().get(2, TimeUnit.SECONDS);
        observer.release("survival", 9L, consumer);
        UUID second = UUID.randomUUID();
        observer.observeAndLoad("survival", 9L, second).toCompletableFuture().get(2, TimeUnit.SECONDS);
        assertTrue(registry.isReadable("survival", 9L));
        observer.release("survival", 9L, second);
    }

    private static ClanStateSnapshot sampleSnapshot(long clanId) {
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
                1L,
                Collections.singletonList(new ClanMemberSnapshot(
                        UUID.randomUUID(), "Leader", true, true, "", 1L, "TAG")));
    }
}

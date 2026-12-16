package net.sacredlabyrinth.phaed.simpleclans.listeners;

import net.sacredlabyrinth.phaed.simpleclans.activeclan.ActiveClanMirrorRegistry;
import net.sacredlabyrinth.phaed.simpleclans.activeclan.api.ActiveClanService;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ActiveClanPlayerListenerTest {

    private ActiveClanService service;
    private ActiveClanMirrorRegistry mirrors;
    private ActiveClanPlayerListener listener;
    private Player player;
    private UUID uuid;

    @BeforeEach
    void setUp() {
        service = mock(ActiveClanService.class);
        mirrors = mock(ActiveClanMirrorRegistry.class);
        listener = new ActiveClanPlayerListener(service, mirrors);
        uuid = UUID.randomUUID();
        player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(uuid);
    }

    @Test
    void loginCallsEnsureActiveClan() {
        when(service.ensureActiveClan(player)).thenReturn(CompletableFuture.completedFuture(null));
        PlayerJoinEvent event = mock(PlayerJoinEvent.class);
        when(event.getPlayer()).thenReturn(player);

        listener.onJoin(event);

        verify(service).ensureActiveClan(player);
    }

    @Test
    void quitInvalidatesBeforeDetach() {
        PlayerQuitEvent event = mock(PlayerQuitEvent.class);
        when(event.getPlayer()).thenReturn(player);

        listener.onQuit(event);

        InOrder order = inOrder(service, mirrors);
        order.verify(service).cancelPending(uuid);
        order.verify(mirrors).detach(uuid);
    }
}

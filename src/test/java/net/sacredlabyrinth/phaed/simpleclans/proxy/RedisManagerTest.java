package net.sacredlabyrinth.phaed.simpleclans.proxy;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.LeagueManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SyncSettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.proxy.redis.RedisSyncMessage;
import net.sacredlabyrinth.phaed.simpleclans.proxy.redis.RedisSyncMessageType;
import net.sacredlabyrinth.phaed.simpleclans.proxy.redis.RedisPresenceService;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;

class RedisManagerTest {

    private SimpleClans plugin;
    private SyncSettingsManager syncSettings;

    @BeforeEach
    void setUp() {
        plugin = mock(SimpleClans.class);
        syncSettings = mock(SyncSettingsManager.class);
        when(plugin.getSyncSettingsManager()).thenReturn(syncSettings);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("RedisManagerTest"));
        when(syncSettings.getServerId()).thenReturn("survival-1");
        when(syncSettings.getRedisChannel()).thenReturn("simpleclans:test");
        when(syncSettings.getRedisUri()).thenReturn("");
    }

    @Test
    void ignoresSelfEvent() {
        AtomicInteger scheduled = new AtomicInteger();
        RedisManager manager = new RedisManager(plugin, name -> null,
                task -> scheduled.incrementAndGet(), Collections::emptyList);

        manager.handleMessage(new RedisSyncMessage(RedisSyncMessageType.LEAGUE_POINTS_CHANGED, "survival-1"));

        assertEquals(0, scheduled.get());
    }

    @Test
    void serverNameComesFromSyncSettings() {
        RedisManager manager = new RedisManager(plugin, name -> null, Runnable::run, Collections::emptyList);

        assertEquals("survival-1", manager.getServerName());
    }

    @Test
    void degradedStatusKeepsLocalOnlineChecksWorking() {
        Player player = mock(Player.class);
        RedisManager manager = new RedisManager(plugin, name -> "Tanz".equals(name) ? player : null,
                Runnable::run, Collections::emptyList);

        manager.start();

        assertTrue(manager.getStatus().startsWith("degraded:"));
        assertTrue(manager.isOnline("Tanz"));
    }

    @Test
    void privateMessageRoutesToLocalTarget() {
        Player player = mock(Player.class);
        RedisManager manager = new RedisManager(plugin, name -> "Tanz".equals(name) ? player : null,
                Runnable::run, Collections::emptyList);

        manager.handleMessageOnPrimaryThread(new RedisSyncMessage(RedisSyncMessageType.PRIVATE_MESSAGE, "survival-2")
                .setPlayerName("Tanz")
                .setPayload("hello"));

        verify(player).sendMessage("hello");
    }

    @Test
    void leagueInvalidationReloadsLeagueManager() {
        LeagueManager leagueManager = mock(LeagueManager.class);
        when(plugin.getLeagueManager()).thenReturn(leagueManager);
        RedisManager manager = new RedisManager(plugin, name -> null, Runnable::run, Collections::emptyList);

        manager.handleMessageOnPrimaryThread(new RedisSyncMessage(RedisSyncMessageType.LEAGUE_PERIOD_CHANGED, "survival-2")
                .setPeriodSlug("mensal-2026-06"));

        verify(leagueManager).reload();
    }

    @Test
    void broadcastMessageFromRemoteServerReachesLocalPlayers() {
        Player player = mock(Player.class);
        RedisManager manager = new RedisManager(plugin, name -> null, Runnable::run,
                () -> Collections.singletonList(player));

        manager.handleMessageOnPrimaryThread(new RedisSyncMessage(RedisSyncMessageType.BROADCAST_MESSAGE, "survival-2")
                .setPayload("* network message"));

        verify(player).sendMessage("* network message");
    }

    @Test
    void remotePermissionRequestIsCheckedOnlyOnTargetServer() {
        Player target = mock(Player.class);
        UUID uuid = UUID.randomUUID();
        when(target.getUniqueId()).thenReturn(uuid);
        when(target.hasPermission("simpleclans.leader.promotable")).thenReturn(true);
        when(syncSettings.getGroupId()).thenReturn("survival");
        RedisManager manager = new RedisManager(plugin, name -> "Sepharoth".equals(name) ? target : null,
                Runnable::run, Collections::emptyList);
        String payload = "{\"correlationId\":\"c1\",\"groupId\":\"survival\","
                + "\"sourceServerId\":\"survival-2\",\"targetServerId\":\"survival-1\","
                + "\"targetUuid\":\"" + uuid + "\",\"targetName\":\"Sepharoth\","
                + "\"permission\":\"simpleclans.leader.promotable\",\"expiresAt\":"
                + (System.currentTimeMillis() + 10000L) + "}";
        manager.handleMessageOnPrimaryThread(new RedisSyncMessage(
                RedisSyncMessageType.PLAYER_ACTION_REQUEST, "survival-2")
                .setClanGroupId("survival").setPayload(payload));

        verify(target).hasPermission("simpleclans.leader.promotable");
        verify(target, never()).sendMessage(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void isPresentInInstanceGroupReturnsFalseWhenRedisUnavailable() {
        Player player = mock(Player.class);
        RedisManager manager = new RedisManager(plugin, name -> null, Runnable::run, Collections::emptyList);

        assertFalse(manager.isPresentInInstanceGroup(player));
    }

    @Test
    void isPresentInInstanceGroupMatchesUuidInRedis() throws Exception {
        UUID uuid = UUID.randomUUID();
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(uuid);
        when(player.getName()).thenReturn("Sepharoth");
        when(syncSettings.getGroupId()).thenReturn("survival");

        RedisManager manager = new RedisManager(plugin, name -> null, Runnable::run, Collections::emptyList);
        setField(manager, "status", "ok");
        setField(manager, "presenceService", mock(RedisPresenceService.class));
        List<NetworkPlayerRef> players = Collections.singletonList(
                new NetworkPlayerRef(uuid, "Sepharoth", "survival-coragem"));
        setField(manager, "networkPlayers", players);

        assertTrue(manager.isPresentInInstanceGroup(player));
    }

    @Test
    void isPresentInInstanceGroupRejectsMismatchedUuid() throws Exception {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getName()).thenReturn("Sepharoth");
        when(syncSettings.getGroupId()).thenReturn("survival");

        RedisManager manager = new RedisManager(plugin, name -> null, Runnable::run, Collections::emptyList);
        setField(manager, "status", "ok");
        setField(manager, "presenceService", mock(RedisPresenceService.class));
        List<NetworkPlayerRef> players = Collections.singletonList(
                new NetworkPlayerRef(UUID.randomUUID(), "Sepharoth", "survival-coragem"));
        setField(manager, "networkPlayers", players);

        assertFalse(manager.isPresentInInstanceGroup(player));
    }

    @Test
    void removePresenceUsesConfiguredDelay() throws Exception {
        AtomicReference<Runnable> captured = new AtomicReference<>();
        AtomicLong capturedDelay = new AtomicLong();
        when(syncSettings.getPresenceRemoveDelaySeconds()).thenReturn(5);

        RedisPresenceService presence = mock(RedisPresenceService.class);
        RedisManager manager = new RedisManager(plugin, name -> null, Runnable::run,
                Collections::emptyList, Runnable::run,
                (task, delay) -> {
                    captured.set(task);
                    capturedDelay.set(delay);
                });
        setField(manager, "status", "ok");
        setField(manager, "presenceService", presence);

        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getName()).thenReturn("Sepharoth");

        manager.removePresence(player);

        assertEquals(100L, capturedDelay.get());
        captured.get().run();
        verify(presence).remove(player);
    }

    private static void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}

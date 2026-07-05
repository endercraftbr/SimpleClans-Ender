package net.sacredlabyrinth.phaed.simpleclans.proxy;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.LeagueManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.StorageManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SyncSettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.proxy.redis.RedisSyncMessage;
import net.sacredlabyrinth.phaed.simpleclans.proxy.redis.RedisSyncMessageType;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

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
    void clanInvalidationReloadsFromStorage() {
        StorageManager storage = mock(StorageManager.class);
        ClanManager clans = mock(ClanManager.class);
        Clan reloaded = mock(Clan.class);
        when(plugin.getStorageManager()).thenReturn(storage);
        when(plugin.getClanManager()).thenReturn(clans);
        when(storage.retrieveOneClan("abc")).thenReturn(reloaded);
        when(clans.getClan("abc")).thenReturn(null);

        RedisManager manager = new RedisManager(plugin, name -> null, Runnable::run, Collections::emptyList);

        manager.handleMessageOnPrimaryThread(new RedisSyncMessage(RedisSyncMessageType.CLAN_CHANGED, "survival-2")
                .setClanTag("abc"));

        verify(storage).retrieveOneClan("abc");
        verify(clans).importClan(reloaded);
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
}

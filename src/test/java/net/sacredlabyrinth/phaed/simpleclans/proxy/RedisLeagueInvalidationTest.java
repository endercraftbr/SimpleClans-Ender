package net.sacredlabyrinth.phaed.simpleclans.proxy;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.LeagueManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SyncSettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.proxy.redis.RedisSyncMessage;
import net.sacredlabyrinth.phaed.simpleclans.proxy.redis.RedisSyncMessageType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RedisLeagueInvalidationTest {

    private SimpleClans plugin;
    private SyncSettingsManager syncSettings;
    private LeagueManager leagueManager;

    @BeforeEach
    void setUp() {
        plugin = mock(SimpleClans.class);
        syncSettings = mock(SyncSettingsManager.class);
        leagueManager = mock(LeagueManager.class);
        when(plugin.getSyncSettingsManager()).thenReturn(syncSettings);
        when(plugin.getLeagueManager()).thenReturn(leagueManager);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("RedisLeagueInvalidationTest"));
        when(syncSettings.getServerId()).thenReturn("survival-1");
        when(syncSettings.getRedisChannel()).thenReturn("simpleclans:test");
        when(syncSettings.getRedisUri()).thenReturn("");
    }

    @Test
    void pointsUpdateCarriesCompositeIdentity() {
        RedisSyncMessage message = new RedisSyncMessage(RedisSyncMessageType.LEAGUE_POINTS_CHANGED, "node-1")
                .setPeriodSlug("monthly-2026-07")
                .setClanGroupId("survival")
                .setClanId(42L);

        assertEquals("monthly-2026-07", message.getPeriodSlug());
        assertEquals("survival", message.getClanGroupId());
        assertEquals(42L, message.getClanId());
    }

    @Test
    void pointsInvalidationReloadsLeagueManager() {
        RedisManager manager = new RedisManager(plugin, name -> null, Runnable::run, Collections::emptyList);

        manager.handleMessageOnPrimaryThread(new RedisSyncMessage(RedisSyncMessageType.LEAGUE_POINTS_CHANGED, "survival-2")
                .setPeriodSlug("monthly-2026-07")
                .setClanGroupId("survival")
                .setClanId(42L));

        verify(leagueManager).reload();
    }

    @Test
    void rewardRunEventRemoved() {
        assertNull(enumValue("LEAGUE_REWARD_RUN_CHANGED"));
    }

    private static RedisSyncMessageType enumValue(String name) {
        try {
            return RedisSyncMessageType.valueOf(name);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }
}

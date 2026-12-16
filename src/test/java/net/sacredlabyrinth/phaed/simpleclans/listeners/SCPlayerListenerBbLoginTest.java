package net.sacredlabyrinth.phaed.simpleclans.listeners;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.PermissionsManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.RequestManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.StorageManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SyncSettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateService;
import net.sacredlabyrinth.phaed.simpleclans.state.StateMutationResult;
import net.sacredlabyrinth.phaed.simpleclans.proxy.ProxyManager;
import net.sacredlabyrinth.phaed.simpleclans.proxy.SyncMethod;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.PluginManager;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.BB_LOGIN_SIZE;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.BB_SHOW_ON_GROUP_ENTRY_ONLY;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.BB_SHOW_ON_LOGIN;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.BLACKLISTED_WORLDS;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.CLANCHAT_LISTENER_PRIORITY;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SCPlayerListenerBbLoginTest {

    private MockedStatic<Bukkit> bukkitStatic;
    private BukkitScheduler scheduler;

    private SimpleClans plugin;
    private SettingsManager settingsManager;
    private SyncSettingsManager syncSettingsManager;
    private ProxyManager proxyManager;
    private ClanManager clanManager;
    private PermissionsManager permissionsManager;
    private RequestManager requestManager;
    private SCPlayerListener listener;
    private Player player;
    private ClanPlayer clanPlayer;
    private Clan clan;
    private UUID uuid;

    @BeforeEach
    void setUp() {
        plugin = mock(SimpleClans.class);
        settingsManager = mock(SettingsManager.class);
        syncSettingsManager = mock(SyncSettingsManager.class);
        proxyManager = mock(ProxyManager.class);
        clanManager = mock(ClanManager.class);
        permissionsManager = mock(PermissionsManager.class);
        requestManager = mock(RequestManager.class);
        Server server = mock(Server.class);
        PluginManager pluginManager = mock(PluginManager.class);
        scheduler = mock(BukkitScheduler.class);

        bukkitStatic = Mockito.mockStatic(Bukkit.class);
        bukkitStatic.when(Bukkit::getScheduler).thenReturn(scheduler);
        when(scheduler.runTaskLater(eq(plugin), any(Runnable.class), anyLong())).thenAnswer(invocation -> {
            Runnable task = invocation.getArgument(1);
            task.run();
            return mock(BukkitTask.class);
        });

        when(plugin.getSettingsManager()).thenReturn(settingsManager);
        when(plugin.getSyncSettingsManager()).thenReturn(syncSettingsManager);
        when(plugin.getProxyManager()).thenReturn(proxyManager);
        when(plugin.getClanManager()).thenReturn(clanManager);
        when(plugin.getPermissionsManager()).thenReturn(permissionsManager);
        when(plugin.getRequestManager()).thenReturn(requestManager);
        when(plugin.getServer()).thenReturn(server);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("SCPlayerListenerBbLoginTest"));
        when(plugin.getStorageManager()).thenReturn(mock(StorageManager.class));
        ClanStateService clanStateService = mock(ClanStateService.class);
        when(plugin.getClanStateService()).thenReturn(clanStateService);
        when(clanStateService.updatePlayer(org.mockito.ArgumentMatchers.any()))
                .thenReturn(CompletableFuture.completedFuture(
                        StateMutationResult.applied(UUID.randomUUID(), 1L)));
        when(clanStateService.updateClan(org.mockito.ArgumentMatchers.any()))
                .thenReturn(CompletableFuture.completedFuture(
                        StateMutationResult.applied(UUID.randomUUID(), 1L)));
        when(server.getPluginManager()).thenReturn(pluginManager);
        when(settingsManager.getString(CLANCHAT_LISTENER_PRIORITY)).thenReturn("NORMAL");
        when(settingsManager.getStringList(BLACKLISTED_WORLDS)).thenReturn(Collections.emptyList());
        when(settingsManager.is(BB_SHOW_ON_LOGIN)).thenReturn(true);
        when(settingsManager.is(BB_SHOW_ON_GROUP_ENTRY_ONLY)).thenReturn(true);
        when(settingsManager.getInt(BB_LOGIN_SIZE)).thenReturn(6);
        when(syncSettingsManager.getMethod()).thenReturn(SyncMethod.REDIS);

        listener = new SCPlayerListener(plugin);

        uuid = UUID.randomUUID();
        player = mock(Player.class);
        World world = mock(World.class);
        when(player.getUniqueId()).thenReturn(uuid);
        when(player.getName()).thenReturn("Sepharoth");
        when(player.getWorld()).thenReturn(world);
        when(world.getName()).thenReturn("world");

        clanPlayer = mock(ClanPlayer.class);
        clan = mock(Clan.class);
        when(clanManager.getCreateClanPlayer(uuid)).thenReturn(clanPlayer);
        when(clanManager.getAnyClanPlayer(uuid)).thenReturn(clanPlayer);
        when(clanManager.findClanPlayerWithDuplicateName("Sepharoth", uuid)).thenReturn(null);
        when(clanManager.versionOf(org.mockito.ArgumentMatchers.any())).thenReturn(0L);
        when(clanPlayer.isBbEnabled()).thenReturn(true);
        when(clanPlayer.getUniqueId()).thenReturn(uuid);
        when(clanPlayer.getName()).thenReturn("Sepharoth");
        when(clanPlayer.getStateVersion()).thenReturn(0L);
        when(clanPlayer.getClan()).thenReturn(clan);
        when(clan.getDatabaseId()).thenReturn(1L);
        when(clan.isVerified()).thenReturn(true);
        when(clan.getTag()).thenReturn("tag");
        when(clan.getColorTag()).thenReturn("&4tag");
        when(clan.getName()).thenReturn("Test Clan");
        when(clan.getDescription()).thenReturn("");
        when(clan.isFriendlyFire()).thenReturn(false);
        when(clan.getFounded()).thenReturn(0L);
        when(clan.getLastUsed()).thenReturn(0L);
        when(clan.getPackedAllies()).thenReturn("");
        when(clan.getPackedRivals()).thenReturn("");
        when(clan.getPackedBb()).thenReturn("");
        when(clan.getFlagsWithoutBankSettings()).thenReturn("");
        when(clan.isMemberFeeEnabled()).thenReturn(false);
        when(clan.getMemberFee()).thenReturn(0.0);
        when(clan.getRanks()).thenReturn(Collections.emptyList());
        when(clan.getDefaultRank()).thenReturn("");
        when(clan.getBanner()).thenReturn(null);
        when(clan.getMembers()).thenReturn(Collections.singletonList(clanPlayer));
        when(clanPlayer.isLeader()).thenReturn(false);
        when(clanPlayer.isTrusted()).thenReturn(false);
        when(clanPlayer.getRankId()).thenReturn("");
        when(clanPlayer.getJoinDate()).thenReturn(0L);
        when(clanPlayer.isFriendlyFire()).thenReturn(false);
        when(clanPlayer.getNeutralKills()).thenReturn(0);
        when(clanPlayer.getRivalKills()).thenReturn(0);
        when(clanPlayer.getCivilianKills()).thenReturn(0);
        when(clanPlayer.getAllyKills()).thenReturn(0);
        when(clanPlayer.getDeaths()).thenReturn(0);
        when(clanPlayer.getLastSeen()).thenReturn(0L);
        when(clanPlayer.getPackedPastClans()).thenReturn("");
        when(clanPlayer.getResignTimes()).thenReturn(Collections.emptyMap());
        when(clanPlayer.getFlags()).thenReturn("");
        when(clanPlayer.getLocale()).thenReturn(null);
        when(clanPlayer.isMutedAlly()).thenReturn(false);
        when(clanPlayer.isMuted()).thenReturn(false);
        when(player.isOnline()).thenReturn(true);
    }

    @AfterEach
    void tearDown() {
        bukkitStatic.close();
    }

    @Test
    void joinWithoutGroupPresenceShowsBulletinBoard() {
        when(proxyManager.isPresentInInstanceGroup(player)).thenReturn(false);
        PlayerJoinEvent event = mock(PlayerJoinEvent.class);
        when(event.getPlayer()).thenReturn(player);

        listener.onPlayerJoin(event);

        verify(clan).displayBb(eq(player), anyInt());
        verify(proxyManager).isPresentInInstanceGroup(player);
        verify(proxyManager).refreshPresence(player);
    }

    @Test
    void joinWithGroupPresenceSkipsBulletinBoard() {
        when(proxyManager.isPresentInInstanceGroup(player)).thenReturn(true);
        PlayerJoinEvent event = mock(PlayerJoinEvent.class);
        when(event.getPlayer()).thenReturn(player);

        listener.onPlayerJoin(event);

        verify(clan, never()).displayBb(any(Player.class), anyInt());
        verify(proxyManager).isPresentInInstanceGroup(player);
        verify(proxyManager).refreshPresence(player);
    }

    @Test
    void joinWithLegacyGroupEntrySettingShowsBulletinBoardEvenWhenPresent() {
        when(settingsManager.is(BB_SHOW_ON_GROUP_ENTRY_ONLY)).thenReturn(false);
        when(proxyManager.isPresentInInstanceGroup(player)).thenReturn(true);
        PlayerJoinEvent event = mock(PlayerJoinEvent.class);
        when(event.getPlayer()).thenReturn(player);

        listener.onPlayerJoin(event);

        verify(clan).displayBb(eq(player), anyInt());
        verify(proxyManager, never()).isPresentInInstanceGroup(player);
    }
}

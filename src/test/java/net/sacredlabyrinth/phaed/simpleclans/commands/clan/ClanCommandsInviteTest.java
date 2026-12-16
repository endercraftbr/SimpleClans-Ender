package net.sacredlabyrinth.phaed.simpleclans.commands.clan;

import net.sacredlabyrinth.phaed.simpleclans.ChatBlock;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.Request;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.RequestManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.proxy.NetworkActionStatus;
import net.sacredlabyrinth.phaed.simpleclans.proxy.NetworkPlayerRef;
import net.sacredlabyrinth.phaed.simpleclans.proxy.ProxyManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.CLAN_MAX_MEMBERS;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClanCommandsInviteTest {

    @Test
    void pendingInviteIsRejectedBeforeChargingAgain() throws Exception {
        ClanCommands commands = new ClanCommands();
        SimpleClans plugin = mock(SimpleClans.class);
        SettingsManager settings = mock(SettingsManager.class);
        ClanManager clanManager = mock(ClanManager.class);
        RequestManager requestManager = mock(RequestManager.class);
        ProxyManager proxyManager = mock(ProxyManager.class);
        inject(commands, "plugin", plugin);
        inject(commands, "settings", settings);
        inject(commands, "cm", clanManager);
        inject(commands, "requestManager", requestManager);

        Player sender = mock(Player.class);
        Player target = mock(Player.class);
        ClanPlayer requester = mock(ClanPlayer.class);
        ClanPlayer invitedClanPlayer = mock(ClanPlayer.class);
        Clan clan = mock(Clan.class);
        UUID senderId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        NetworkPlayerRef targetRef = new NetworkPlayerRef(targetId, "Target", "server-1");

        when(plugin.getProxyManager()).thenReturn(proxyManager);
        when(sender.getUniqueId()).thenReturn(senderId);
        when(sender.isOnline()).thenReturn(true);
        when(requester.getUniqueId()).thenReturn(senderId);
        when(clan.getMembers()).thenReturn(Collections.singletonList(requester));
        when(clan.isVerified()).thenReturn(true);
        when(proxyManager.findOnlinePlayer("Target")).thenReturn(Optional.of(targetRef));
        when(proxyManager.supportsNetworkRequests()).thenReturn(false);
        when(clanManager.getMinutesBeforeRejoin(invitedClanPlayer, clan)).thenReturn(0L);
        when(settings.getInt(CLAN_MAX_MEMBERS)).thenReturn(100);
        when(requestManager.getPendingInvite("Target")).thenReturn(Optional.of(mock(Request.class)));

        try (MockedStatic<SimpleClans> lang = mockStatic(SimpleClans.class);
             MockedStatic<ChatBlock> chat = mockStatic(ChatBlock.class);
             MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            lang.when(() -> SimpleClans.lang(anyString(), any(Player.class), any(Object[].class)))
                    .thenReturn("already invited");
            bukkit.when(() -> Bukkit.getPlayer(targetId)).thenReturn(target);

            invokeFinishInvite(commands, sender, requester, clan, invitedClanPlayer, targetRef);
        }

        verify(clanManager, never()).purchaseInvite(sender);
        verify(requestManager, never()).addInviteRequest(any(), anyString(), any());
    }

    private static void invokeFinishInvite(ClanCommands commands, Player sender, ClanPlayer requester, Clan clan,
                                           ClanPlayer invited, NetworkPlayerRef target) throws Exception {
        Method method = ClanCommands.class.getDeclaredMethod("finishInvite", Player.class, ClanPlayer.class,
                Clan.class, ClanPlayer.class, NetworkPlayerRef.class, NetworkActionStatus.class);
        method.setAccessible(true);
        method.invoke(commands, sender, requester, clan, invited, target, NetworkActionStatus.ALLOWED);
    }

    private static void inject(ClanCommands commands, String fieldName, Object value) throws Exception {
        Field field = ClanCommands.class.getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(commands, value);
    }
}

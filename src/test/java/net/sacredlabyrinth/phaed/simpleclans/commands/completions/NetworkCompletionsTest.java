package net.sacredlabyrinth.phaed.simpleclans.commands.completions;

import co.aikar.commands.BukkitCommandCompletionContext;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.proxy.NetworkPlayerRef;
import net.sacredlabyrinth.phaed.simpleclans.proxy.ProxyManager;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NetworkCompletionsTest {

    @Test
    void networkNonMembersIncludesRemotePlayerAndExcludesMembers() throws Exception {
        SimpleClans plugin = mock(SimpleClans.class);
        ClanManager clans = mock(ClanManager.class);
        ProxyManager proxy = mock(ProxyManager.class);
        UUID remoteUuid = UUID.randomUUID();
        UUID memberUuid = UUID.randomUUID();
        when(plugin.getClanManager()).thenReturn(clans);
        when(plugin.getProxyManager()).thenReturn(proxy);
        when(proxy.getOnlinePlayers()).thenReturn(Arrays.asList(
                new NetworkPlayerRef(remoteUuid, "Sepharoth", "survival-coragem"),
                new NetworkPlayerRef(memberUuid, "Tanz", "survival")));
        when(clans.getClanByPlayerUniqueId(memberUuid)).thenReturn(mock(net.sacredlabyrinth.phaed.simpleclans.Clan.class));

        Collection<String> result = new NetworkNonMembersCompletion(plugin)
                .getCompletions(mock(BukkitCommandCompletionContext.class));

        assertEquals(Collections.singletonList("Sepharoth"), result);
    }

    @Test
    void knownPlayersIncludesStoredOfflinePlayers() throws Exception {
        SimpleClans plugin = mock(SimpleClans.class);
        ClanManager clans = mock(ClanManager.class);
        ClanPlayer offline = mock(ClanPlayer.class);
        when(plugin.getClanManager()).thenReturn(clans);
        when(clans.getAllClanPlayers()).thenReturn(Collections.singletonList(offline));
        when(offline.getName()).thenReturn("OfflinePlayer");

        Collection<String> result = new KnownPlayersCompletion(plugin)
                .getCompletions(mock(BukkitCommandCompletionContext.class));

        assertEquals(Collections.singletonList("OfflinePlayer"), result);
    }
}

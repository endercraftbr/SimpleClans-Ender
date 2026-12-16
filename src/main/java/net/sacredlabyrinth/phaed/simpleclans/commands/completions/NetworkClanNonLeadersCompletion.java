package net.sacredlabyrinth.phaed.simpleclans.commands.completions;

import co.aikar.commands.BukkitCommandCompletionContext;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.proxy.NetworkPlayerRef;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;

@SuppressWarnings("unused")
public class NetworkClanNonLeadersCompletion extends AbstractSyncCompletion {

    public NetworkClanNonLeadersCompletion(@NotNull SimpleClans plugin) {
        super(plugin);
    }

    @Override
    public Collection<String> getCompletions(BukkitCommandCompletionContext context) {
        Player issuer = context.getPlayer();
        Clan clan = issuer == null ? null : clanManager.getClanByPlayerUniqueId(issuer.getUniqueId());
        if (clan == null) {
            return Collections.emptyList();
        }
        Collection<String> result = new ArrayList<>();
        for (NetworkPlayerRef player : plugin.getProxyManager().getOnlinePlayers()) {
            ClanPlayer clanPlayer = clanManager.getClanPlayer(player.getUuid());
            if (clanPlayer != null && clan.equals(clanPlayer.getClan()) && !clanPlayer.isLeader()) {
                result.add(player.getName());
            }
        }
        return result;
    }

    @Override
    public @NotNull String getId() {
        return "network_clan_non_leaders";
    }
}

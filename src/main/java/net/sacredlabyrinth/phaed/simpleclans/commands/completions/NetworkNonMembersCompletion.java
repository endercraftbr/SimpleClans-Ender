package net.sacredlabyrinth.phaed.simpleclans.commands.completions;

import co.aikar.commands.BukkitCommandCompletionContext;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.proxy.NetworkPlayerRef;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;

@SuppressWarnings("unused")
public class NetworkNonMembersCompletion extends AbstractSyncCompletion {

    public NetworkNonMembersCompletion(@NotNull SimpleClans plugin) {
        super(plugin);
    }

    @Override
    public Collection<String> getCompletions(BukkitCommandCompletionContext context) {
        Collection<String> result = new ArrayList<>();
        for (NetworkPlayerRef player : plugin.getProxyManager().getOnlinePlayers()) {
            if (clanManager.getClanByPlayerUniqueId(player.getUuid()) == null) {
                result.add(player.getName());
            }
        }
        return result;
    }

    @Override
    public @NotNull String getId() {
        return "network_non_members";
    }
}

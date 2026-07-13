package net.sacredlabyrinth.phaed.simpleclans.commands.completions;

import co.aikar.commands.BukkitCommandCompletionContext;
import co.aikar.commands.InvalidCommandArgument;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.utils.NetworkPlayerResolver;
import net.sacredlabyrinth.phaed.simpleclans.utils.VanishUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

@SuppressWarnings("unused")
public class PlayersCompletion extends AbstractSyncCompletion {

    public PlayersCompletion(@NotNull SimpleClans plugin) {
        super(plugin);
    }

    @Override
    public @NotNull String getId() {
        return "players";
    }

    @Override
    public Collection<String> getCompletions(BukkitCommandCompletionContext c) throws InvalidCommandArgument {
        Set<String> names = new HashSet<>(NetworkPlayerResolver.getNetworkOnlineNames());
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (!c.hasConfig("ignore_vanished") || !VanishUtils.isVanished(c.getSender(), player)) {
                names.add(player.getName());
            }
        }
        return names;
    }
}

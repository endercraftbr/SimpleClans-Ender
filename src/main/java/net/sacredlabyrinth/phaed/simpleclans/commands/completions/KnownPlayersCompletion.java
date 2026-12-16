package net.sacredlabyrinth.phaed.simpleclans.commands.completions;

import co.aikar.commands.BukkitCommandCompletionContext;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;
import java.util.stream.Collectors;

@SuppressWarnings("unused")
public class KnownPlayersCompletion extends AbstractSyncCompletion {

    public KnownPlayersCompletion(@NotNull SimpleClans plugin) {
        super(plugin);
    }

    @Override
    public Collection<String> getCompletions(BukkitCommandCompletionContext context) {
        return clanManager.getAllClanPlayers().stream()
                .map(ClanPlayer::getName)
                .filter(name -> name != null && !"null".equalsIgnoreCase(name))
                .distinct()
                .collect(Collectors.toList());
    }

    @Override
    public @NotNull String getId() {
        return "known_players";
    }
}

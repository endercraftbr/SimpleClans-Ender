package net.sacredlabyrinth.phaed.simpleclans.commands.completions;

import co.aikar.commands.BukkitCommandCompletionContext;
import co.aikar.commands.InvalidCommandArgument;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueGroupRegistry;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public class LeagueGroupCompletion extends AbstractSyncCompletion {

    public LeagueGroupCompletion(@NotNull SimpleClans plugin) {
        super(plugin);
    }

    @Override
    public Collection<String> getCompletions(BukkitCommandCompletionContext context) throws InvalidCommandArgument {
        LeagueGroupRegistry registry = plugin.getLeagueGroupRegistry();
        if (registry == null) {
            return java.util.Collections.emptyList();
        }
        return new ArrayList<>(registry.getGroups().keySet());
    }

    @Override
    public @NotNull String getId() {
        return "leaguegroups";
    }
}

package net.sacredlabyrinth.phaed.simpleclans.commands.completions;

import co.aikar.commands.BukkitCommandCompletionContext;
import co.aikar.commands.InvalidCommandArgument;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

public class LeaguePeriodCompletion extends AbstractSyncCompletion {

    public LeaguePeriodCompletion(@NotNull SimpleClans plugin) {
        super(plugin);
    }

    @Override
    public Collection<String> getCompletions(BukkitCommandCompletionContext context) throws InvalidCommandArgument {
        return plugin.getLeagueManager().getRecentPeriodSlugs(20);
    }

    @Override
    public @NotNull String getId() {
        return "leagueperiods";
    }
}

package net.sacredlabyrinth.phaed.simpleclans.commands.conditions;

import co.aikar.commands.BukkitCommandIssuer;
import co.aikar.commands.ConditionContext;
import co.aikar.commands.ConditionFailedException;
import co.aikar.commands.InvalidCommandArgument;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.runtime.ClanRuntime;
import net.sacredlabyrinth.phaed.simpleclans.sync.state.ClanStateRuntime;
import org.jetbrains.annotations.NotNull;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

@SuppressWarnings("unused")
public class ClanStateReadyCondition extends AbstractCommandCondition {

    public ClanStateReadyCondition(@NotNull SimpleClans plugin) {
        super(plugin);
    }

    @Override
    @NotNull
    public String getId() {
        return "clan_state_ready";
    }

    @Override
    public void validateCondition(ConditionContext<BukkitCommandIssuer> context) throws InvalidCommandArgument {
        if (plugin.getRuntime() != ClanRuntime.FULL) {
            return;
        }
        ClanStateRuntime runtime = plugin.getClanStateRuntime();
        if (runtime == null) {
            return;
        }
        if (runtime.isServingReads()) {
            return;
        }
        String key = runtime.getPhase().name().equals("BOOTSTRAPPING")
                ? "state.sync.bootstrapping"
                : "state.sync.unavailable";
        throw new ConditionFailedException(lang(key, context.getIssuer().getPlayer()));
    }
}

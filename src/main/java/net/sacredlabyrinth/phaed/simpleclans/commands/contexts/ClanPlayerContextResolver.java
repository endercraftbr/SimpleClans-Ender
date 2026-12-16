package net.sacredlabyrinth.phaed.simpleclans.commands.contexts;

import co.aikar.commands.BukkitCommandExecutionContext;
import co.aikar.commands.InvalidCommandArgument;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.runtime.ClanRuntime;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

@SuppressWarnings("unused")
public class ClanPlayerContextResolver extends AbstractIssuerOnlyContextResolver<ClanPlayer> {
    public ClanPlayerContextResolver(@NotNull SimpleClans plugin) {
        super(plugin);
    }

    @Override
    public ClanPlayer getContext(BukkitCommandExecutionContext context) throws InvalidCommandArgument {
        Player player = Contexts.assertPlayer(context.getIssuer());
        if (plugin.getRuntime() == ClanRuntime.EVENTS) {
            ClanPlayer cp = clanManager.getMirrorPlayer(player.getUniqueId());
            if (cp == null) {
                throw new InvalidCommandArgument(lang("not.a.member.of.any.clan", player), false);
            }
            return cp;
        }
        return clanManager.getCreateClanPlayer(player.getUniqueId());
    }

    @Override
    public Class<ClanPlayer> getType() {
        return ClanPlayer.class;
    }
}

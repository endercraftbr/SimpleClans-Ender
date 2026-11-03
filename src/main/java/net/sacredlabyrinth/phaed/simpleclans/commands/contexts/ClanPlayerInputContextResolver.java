package net.sacredlabyrinth.phaed.simpleclans.commands.contexts;

import co.aikar.commands.BukkitCommandExecutionContext;
import co.aikar.commands.InvalidCommandArgument;
import co.aikar.commands.MinecraftMessageKeys;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.commands.ClanPlayerInput;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.utils.NetworkPlayerResolver;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.regex.Pattern;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.USERNAME_REGEX;

@SuppressWarnings("unused")
public class ClanPlayerInputContextResolver extends AbstractInputOnlyContextResolver<ClanPlayerInput> {

    private final Pattern validUsername;

    public ClanPlayerInputContextResolver(@NotNull SimpleClans plugin) {
        super(plugin);
        validUsername = Pattern.compile(plugin.getSettingsManager().getString(USERNAME_REGEX));
    }

    @Override
    public ClanPlayerInput getContext(BukkitCommandExecutionContext context) throws InvalidCommandArgument {
        String arg = context.popFirstArg();
        ClanManager clanManager = plugin.getClanManager();
        Clan preferClan = issuerClan(context);

        UUID uuid = parseUuid(arg);
        if (uuid != null) {
            ClanPlayer byUuid = clanManager.getAnyClanPlayer(uuid);
            if (byUuid == null) {
                throw new InvalidCommandArgument(lang("user.hasnt.played.before", context.getSender()));
            }
            return new ClanPlayerInput(byUuid);
        }

        if (!validUsername.matcher(arg).matches()) {
            throw new InvalidCommandArgument(MinecraftMessageKeys.IS_NOT_A_VALID_NAME, "{name}", arg);
        }

        ClanPlayer cp = clanManager.resolveNamedPlayer(arg, preferClan);
        if (cp == null) {
            cp = NetworkPlayerResolver.resolveClanPlayer(arg);
        }
        if (cp == null) {
            throw new InvalidCommandArgument(lang("user.hasnt.played.before", context.getSender()));
        }

        return new ClanPlayerInput(cp);
    }

    private @Nullable Clan issuerClan(BukkitCommandExecutionContext context) {
        if (!(context.getSender() instanceof Player)) {
            return null;
        }
        ClanPlayer self = plugin.getClanManager().getAnyClanPlayer(((Player) context.getSender()).getUniqueId());
        return self == null ? null : self.getClan();
    }

    private static @Nullable UUID parseUuid(String arg) {
        try {
            return UUID.fromString(arg);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    @Override
    public Class<ClanPlayerInput> getType() {
        return ClanPlayerInput.class;
    }

}

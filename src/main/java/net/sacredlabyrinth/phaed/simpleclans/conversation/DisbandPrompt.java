package net.sacredlabyrinth.phaed.simpleclans.conversation;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.bukkit.conversations.Prompt;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static org.bukkit.ChatColor.RED;
import static org.bukkit.ChatColor.YELLOW;

public class DisbandPrompt extends ConfirmationPrompt {

    @Override
    protected Prompt confirm(ClanPlayer sender, Clan clan) {
        if (clan.isPermanent()) {
            return new MessagePromptImpl(RED + lang("cannot.disband.permanent", sender));
        }

        clan.disband(sender.toPlayer(), true, false);
        return new MessagePromptImpl(RED + lang("clan.has.been.disbanded", sender, clan.getName()));
    }

    @Override
    protected @Nullable String getPromptWarning(@NotNull Player player) {
        SimpleClans plugin = SimpleClans.getInstance();
        if (!plugin.getSettingsManager().is(SettingsManager.ConfigField.CLAN_SWITCH_COOLDOWN_ENABLED)) {
            return null;
        }
        int hours = plugin.getSettingsManager().getInt(SettingsManager.ConfigField.CLAN_SWITCH_COOLDOWN_HOURS);
        return YELLOW + lang("leave.cooldown.warning", player, hours);
    }

    @Override
    protected String getPromptTextKey() {
        return "disband.confirmation";
    }

    @Override
    protected String getDeclineTextKey() {
        return "disband.request.cancelled";
    }

}

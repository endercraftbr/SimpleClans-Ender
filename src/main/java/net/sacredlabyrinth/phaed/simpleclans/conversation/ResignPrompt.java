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
import static org.bukkit.ChatColor.AQUA;
import static org.bukkit.ChatColor.RED;
import static org.bukkit.ChatColor.YELLOW;

/**
 * @author roinujnosde
 */
public class ResignPrompt extends ConfirmationPrompt {

    @Override
    protected Prompt confirm(ClanPlayer sender, Clan clan) {
        if (clan.isPermanent() || !sender.isLeader() || clan.getLeaders().size() > 1) {
            clan.addBb(sender.getName(), lang("0.has.resigned", sender.getName()));
            sender.addResignTime(clan.getTag());
            if (clan.removePlayerFromClan(sender.getUniqueId())) {
                return new MessagePromptImpl(AQUA + lang("resign.success", sender));
            }
            return new MessagePromptImpl(RED + lang("not.a.member.of.any.clan", sender));
        } else if (sender.isLeader() && clan.getLeaders().size() == 1) {
            clan.disband(sender.toPlayer(), true, false);
            return new MessagePromptImpl(RED + lang("clan.has.been.disbanded", sender, clan.getName()));
        } else {
            return new MessagePromptImpl(RED + lang("last.leader.cannot.resign.you.must.appoint.another.leader.or.disband.the.clan", sender));
        }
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
        return "resign.confirmation";
    }

    @Override
    protected String getDeclineTextKey() {
        return "resign.request.cancelled";
    }
}

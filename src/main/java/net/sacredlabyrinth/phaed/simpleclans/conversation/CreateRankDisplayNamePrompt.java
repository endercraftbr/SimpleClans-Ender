package net.sacredlabyrinth.phaed.simpleclans.conversation;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.Rank;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.events.CreateRankEvent;
import net.sacredlabyrinth.phaed.simpleclans.managers.PermissionsManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import org.bukkit.Bukkit;
import org.bukkit.conversations.ConversationContext;
import org.bukkit.conversations.Prompt;
import org.bukkit.conversations.StringPrompt;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.CLAN_RANK_MAX_DISPLAY_NAME_LENGTH;
import static org.bukkit.ChatColor.AQUA;
import static org.bukkit.ChatColor.RED;

public class CreateRankDisplayNamePrompt extends StringPrompt {

    @Override
    public @NotNull String getPromptText(@NotNull ConversationContext context) {
        Player forWhom = (Player) context.getForWhom();
        return lang("insert.rank.displayname", forWhom, lang("cancel", forWhom));
    }

    @Override
    public @Nullable Prompt acceptInput(@NotNull ConversationContext context, @Nullable String input) {
        SimpleClans plugin = (SimpleClans) context.getPlugin();
        Player player = (Player) context.getForWhom();
        Clan clan = (Clan) context.getSessionData("clan");
        String rankId = (String) context.getSessionData(CreateRankIdPrompt.RANK_ID_KEY);
        if (clan == null || plugin == null || rankId == null) {
            return END_OF_CONVERSATION;
        }
        if (input == null) {
            return this;
        }

        String trimmed = input.trim();
        String displayName = shouldUseRankIdAsDisplay(trimmed, rankId) ? rankId : trimmed;
        PermissionsManager permissions = plugin.getPermissionsManager();
        SettingsManager settings = plugin.getSettingsManager();

        if (!ChatUtils.isValidMiniMessage(displayName)) {
            return new MessagePromptImpl(RED + lang("invalid.minimessage.syntax", player), this);
        }
        if (ChatUtils.containsFormatting(displayName) && !permissions.has(player, "simpleclans.leader.coloredrank")) {
            return new MessagePromptImpl(RED + lang("you.cannot.set.colored.ranks", player), this);
        }
        int maxLength = settings.getInt(CLAN_RANK_MAX_DISPLAY_NAME_LENGTH);
        if (ChatUtils.stripColors(displayName).length() > maxLength) {
            return new MessagePromptImpl(RED + lang("rank.displayname.cannot.be.longer.than.characters", player, maxLength), this);
        }

        clan.createRank(rankId);
        Rank rank = clan.getRank(rankId);
        if (rank == null) {
            return END_OF_CONVERSATION;
        }
        rank.setDisplayName(displayName);
        Bukkit.getServer().getPluginManager().callEvent(new CreateRankEvent(player, clan, rank));
        plugin.getStorageManager().updateClan(clan, true);
        return new MessagePromptImpl(AQUA + lang("rank.created", player));
    }

    private static boolean shouldUseRankIdAsDisplay(@NotNull String input, @NotNull String rankId) {
        return "-".equals(input) || rankId.equalsIgnoreCase(input);
    }
}

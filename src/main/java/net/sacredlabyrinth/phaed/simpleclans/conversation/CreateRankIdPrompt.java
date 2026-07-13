package net.sacredlabyrinth.phaed.simpleclans.conversation;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.events.PreCreateRankEvent;
import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import net.sacredlabyrinth.phaed.simpleclans.utils.RankNames;
import org.bukkit.Bukkit;
import org.bukkit.conversations.ConversationContext;
import org.bukkit.conversations.Prompt;
import org.bukkit.conversations.StringPrompt;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static org.bukkit.ChatColor.RED;

public class CreateRankIdPrompt extends StringPrompt {

    static final String RANK_ID_KEY = "rank_id";

    @Override
    public @NotNull String getPromptText(@NotNull ConversationContext context) {
        Player forWhom = (Player) context.getForWhom();
        return lang("insert.rank.id", forWhom, lang("cancel", forWhom));
    }

    @Override
    public @Nullable Prompt acceptInput(@NotNull ConversationContext context, @Nullable String input) {
        Player player = (Player) context.getForWhom();
        Clan clan = (Clan) context.getSessionData("clan");
        if (clan == null) {
            return END_OF_CONVERSATION;
        }
        if (input == null) {
            return this;
        }

        if (ChatUtils.containsFormatting(input)) {
            return new MessagePromptImpl(RED + lang("rank.id.no.colors", player), this);
        }

        String rankId = RankNames.normalizeId(input);
        if (!RankNames.isValidId(rankId)) {
            return new MessagePromptImpl(RED + lang("rank.id.invalid", player), this);
        }

        PreCreateRankEvent event = new PreCreateRankEvent(player, clan, rankId);
        Bukkit.getServer().getPluginManager().callEvent(event);
        rankId = event.getRankName();

        if (event.isCancelled()) {
            return null;
        }

        if (clan.hasRank(rankId)) {
            return new MessagePromptImpl(RED + lang("rank.already.exists", player), this);
        }

        context.setSessionData(RANK_ID_KEY, rankId);
        return new CreateRankDisplayNamePrompt();
    }
}

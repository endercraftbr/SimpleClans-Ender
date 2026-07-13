package net.sacredlabyrinth.phaed.simpleclans.conversation;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryController;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.frames.BankFrame;
import org.bukkit.conversations.ConversationContext;
import org.bukkit.conversations.Prompt;
import org.bukkit.conversations.StringPrompt;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static org.bukkit.ChatColor.RED;

public class BankAmountPrompt extends StringPrompt {

    static final Object RETURN_PARENT_KEY = "bank-return-parent";

    public enum Operation {
        WITHDRAW("bank withdraw"),
        DEPOSIT("bank deposit");

        private final String subcommand;

        Operation(String subcommand) {
            this.subcommand = subcommand;
        }

        String getPromptKey() {
            return "bank.amount.prompt." + name().toLowerCase();
        }
    }

    private final Operation operation;

    public BankAmountPrompt(@NotNull Operation operation) {
        this.operation = operation;
    }

    @NotNull
    @Override
    public String getPromptText(@NotNull ConversationContext context) {
        Player player = (Player) context.getForWhom();
        return lang(operation.getPromptKey(), player);
    }

    @Override
    public Prompt acceptInput(@NotNull ConversationContext context, @Nullable String input) {
        Player player = (Player) context.getForWhom();
        if (input == null || input.trim().isEmpty()) {
            return new MessagePromptImpl(RED + lang("bank.amount.cancelled", player));
        }

        String normalized = input.trim().replace(',', '.');
        double amount;
        try {
            amount = Double.parseDouble(normalized);
        } catch (NumberFormatException ex) {
            player.sendMessage(RED + lang("bank.amount.invalid", player));
            return this;
        }

        if (amount <= 0 || Double.isNaN(amount) || Double.isInfinite(amount)) {
            player.sendMessage(RED + lang("bank.amount.invalid", player));
            return this;
        }

        SCFrame parent = (SCFrame) context.getSessionData(RETURN_PARENT_KEY);
        InventoryController.runSubcommand(player, operation.subcommand + " " + amount, false, () -> reopenBankMenu(player, parent));
        return END_OF_CONVERSATION;
    }

    public static void begin(@NotNull Player player, @NotNull Operation operation, @Nullable SCFrame frame) {
        player.closeInventory();
        Map<Object, Object> sessionData = new HashMap<>();
        if (frame != null) {
            sessionData.put(RETURN_PARENT_KEY, frame.getParent());
        }
        new SCConversation(SimpleClans.getInstance(), player, new BankAmountPrompt(operation), sessionData, 60).begin();
    }

    private static void reopenBankMenu(@NotNull Player player, @Nullable SCFrame parent) {
        ClanPlayer clanPlayer = SimpleClans.getInstance().getClanManager().getClanPlayer(player);
        Clan clan = clanPlayer != null ? clanPlayer.getClan() : null;
        if (clan == null) {
            return;
        }
        InventoryDrawer.open(new BankFrame(parent, player, clan));
    }
}

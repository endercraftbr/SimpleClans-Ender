package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.conversation.BankAmountPrompt;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryController;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public final class MenuActionExecutor {

    private final MenuManager menuManager;
    private final MenuFrameRegistry frameRegistry;
    private final MenuPlaceholderResolver placeholderResolver;

    public MenuActionExecutor(@NotNull MenuManager menuManager, @NotNull MenuFrameRegistry frameRegistry,
                              @NotNull MenuPlaceholderResolver placeholderResolver) {
        this.menuManager = menuManager;
        this.frameRegistry = frameRegistry;
        this.placeholderResolver = placeholderResolver;
    }

    public void executeAll(@NotNull List<String> actions, @NotNull Player viewer, @Nullable SCFrame parent,
                           @NotNull MenuContext context, boolean subcommandUpdate) {
        for (String action : actions) {
            execute(action, viewer, parent, context, subcommandUpdate);
        }
    }

    public void execute(@NotNull String rawAction, @NotNull Player viewer, @Nullable SCFrame parent,
                        @NotNull MenuContext context, boolean subcommandUpdate) {
        String raw = rawAction.trim();
        if (!raw.startsWith("[") || !raw.contains("]")) {
            return;
        }
        int end = raw.indexOf(']');
        String type = raw.substring(1, end).trim().toUpperCase();
        String payload = raw.length() > end + 1 ? raw.substring(end + 1).trim() : "";

        switch (type) {
            case "CLOSE_INVENTORY":
                viewer.closeInventory();
                break;
            case "SUBCOMMAND":
                InventoryController.runSubcommand(viewer,
                        placeholderResolver.resolveForCommand(payload, viewer, context), subcommandUpdate);
                break;
            case "COMMAND":
                executeCommand(viewer, payload, context);
                break;
            case "OPEN_MENU":
                menuManager.openMenu(payload, parent, viewer, context);
                break;
            case "OPEN_FRAME":
                frameRegistry.open(payload, parent, viewer, context);
                break;
            case "MESSAGE":
                viewer.sendMessage(placeholderResolver.resolve(payload, viewer, context));
                break;
            case "REFRESH":
                if (parent != null) {
                    InventoryDrawer.open(parent);
                }
                break;
            case "BUILTIN":
                executeBuiltin(payload, viewer, parent, context);
                break;
            default:
                SimpleClans.getInstance().getLogger().warning("Unknown menu action: " + raw);
        }
    }

    private void executeBuiltin(@NotNull String payload, @NotNull Player viewer, @Nullable SCFrame parent,
                                @NotNull MenuContext context) {
        switch (payload.trim().toLowerCase()) {
            case "toggle-global-ff":
                boolean allowed = SimpleClans.getInstance().getSettingsManager().is(
                        net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.GLOBAL_FRIENDLY_FIRE);
                String globalArg = allowed ? "auto" : "allow";
                InventoryController.runSubcommand(viewer, "mod globalff", true, globalArg);
                break;
            case "toggle-personal-ff":
                togglePersonalFf(viewer);
                break;
            case "toggle-clan-ff":
                toggleClanFf(viewer, context);
                break;
            case "toggle-clan-chat":
                toggleClanChat(viewer, parent);
                break;
            case "toggle-ally-chat":
                toggleAllyChat(viewer, parent);
                break;
            case "bank-prompt-withdraw":
                BankAmountPrompt.begin(viewer, BankAmountPrompt.Operation.WITHDRAW, parent);
                break;
            case "bank-prompt-deposit":
                BankAmountPrompt.begin(viewer, BankAmountPrompt.Operation.DEPOSIT, parent);
                break;
            default:
                SimpleClans.getInstance().getLogger().warning("Unknown builtin menu action: " + payload);
        }
    }

    private void togglePersonalFf(@NotNull Player viewer) {
        net.sacredlabyrinth.phaed.simpleclans.ClanPlayer cp = SimpleClans.getInstance().getClanManager().getClanPlayer(viewer);
        if (cp == null) {
            return;
        }
        String arg = cp.isFriendlyFire() ? "auto" : "allow";
        InventoryController.runSubcommand(viewer, "ff", true, arg);
    }

    private void toggleClanFf(@NotNull Player viewer, @NotNull MenuContext context) {
        net.sacredlabyrinth.phaed.simpleclans.Clan clan = context.getClan();
        if (clan == null) {
            return;
        }
        String arg = clan.isFriendlyFire() ? "block" : "allow";
        InventoryController.runSubcommand(viewer, "clanff", true, arg);
    }

    private void toggleClanChat(@NotNull Player viewer, @Nullable SCFrame parent) {
        net.sacredlabyrinth.phaed.simpleclans.ClanPlayer cp = SimpleClans.getInstance().getClanManager().getClanPlayer(viewer);
        if (cp == null) {
            return;
        }
        if (net.sacredlabyrinth.phaed.simpleclans.ClanPlayer.Channel.CLAN.equals(cp.getChannel())) {
            cp.setChannel(net.sacredlabyrinth.phaed.simpleclans.ClanPlayer.Channel.NONE);
        } else {
            cp.setChannel(net.sacredlabyrinth.phaed.simpleclans.ClanPlayer.Channel.CLAN);
        }
        if (parent != null) {
            InventoryDrawer.open(parent);
        }
    }

    private void toggleAllyChat(@NotNull Player viewer, @Nullable SCFrame parent) {
        net.sacredlabyrinth.phaed.simpleclans.ClanPlayer cp = SimpleClans.getInstance().getClanManager().getClanPlayer(viewer);
        if (cp == null) {
            return;
        }
        if (net.sacredlabyrinth.phaed.simpleclans.ClanPlayer.Channel.ALLY.equals(cp.getChannel())) {
            cp.setChannel(net.sacredlabyrinth.phaed.simpleclans.ClanPlayer.Channel.NONE);
        } else {
            cp.setChannel(net.sacredlabyrinth.phaed.simpleclans.ClanPlayer.Channel.ALLY);
        }
        if (parent != null) {
            InventoryDrawer.open(parent);
        }
    }

    private void executeCommand(@NotNull Player viewer, @NotNull String payload, @NotNull MenuContext context) {
        String[] parts = payload.split(";", 2);
        if (parts.length < 2) {
            return;
        }
        String sender = parts[0].trim().toLowerCase();
        String command = placeholderResolver.resolveForCommand(parts[1].trim(), viewer, context);
        if ("console".equals(sender)) {
            // Folia: console commands must be dispatched from the global region thread
            net.sacredlabyrinth.phaed.simpleclans.utils.Scheduler.runGlobal(
                    net.sacredlabyrinth.phaed.simpleclans.SimpleClans.getInstance(),
                    () -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), command));
        } else {
            viewer.performCommand(command);
        }
    }
}

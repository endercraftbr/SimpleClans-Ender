package net.sacredlabyrinth.phaed.simpleclans.listeners;

import net.sacredlabyrinth.phaed.simpleclans.ChatBlock;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer.Channel;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.PermissionsManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import static net.sacredlabyrinth.phaed.simpleclans.ClanPlayer.Channel.CLAN;
import static net.sacredlabyrinth.phaed.simpleclans.ClanPlayer.Channel.NONE;
import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static net.sacredlabyrinth.phaed.simpleclans.chat.SCMessage.Source.SPIGOT;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.CLANCHAT_LISTENER_PRIORITY;

/**
 * Events-runtime chat listener: only the {@code @} clan-chat shortcut and
 * channel routing. Does not handle tag display, quit/storage, requests, or
 * proxy presence.
 */
public final class EventsChatListener implements Listener {

    private final SimpleClans plugin;
    private final SettingsManager settingsManager;

    public EventsChatListener(@NotNull SimpleClans plugin) {
        this.plugin = plugin;
        this.settingsManager = plugin.getSettingsManager();
        registerChatListener();
    }

    private void registerChatListener() {
        EventPriority priority = EventPriority.valueOf(settingsManager.getString(CLANCHAT_LISTENER_PRIORITY));
        plugin.getServer().getPluginManager().registerEvent(AsyncPlayerChatEvent.class, this, priority, (l, e) -> {
            if (!(e instanceof AsyncPlayerChatEvent)) {
                return;
            }
            AsyncPlayerChatEvent event = (AsyncPlayerChatEvent) e;
            Player player = event.getPlayer();
            if (plugin.getClanManager() == null) {
                return;
            }
            ClanPlayer cp = plugin.getClanManager().getClanPlayer(player.getUniqueId());
            if (cp == null) {
                return;
            }

            PermissionsManager pm = plugin.getPermissionsManager();
            String clanChatMessage = getClanChatShortcutMessage(event.getMessage());
            if (clanChatMessage != null) {
                if (!pm.has(player, "simpleclans.member.chat")) {
                    ChatBlock.sendMessage(player, lang("insufficient.permissions", player));
                    event.setCancelled(true);
                    return;
                }
                plugin.getChatManager().processChat(SPIGOT, CLAN, cp, clanChatMessage);
                event.setCancelled(true);
                return;
            }

            Channel channel = cp.getChannel();
            if (channel != NONE) {
                if ((channel == Channel.ALLY && !pm.has(player, "simpleclans.member.ally")) ||
                        (channel == CLAN && !pm.has(player, "simpleclans.member.chat"))) {
                    ChatBlock.sendMessage(player, lang("insufficient.permissions", player));
                    return;
                }
                plugin.getChatManager().processChat(SPIGOT, channel, cp, event.getMessage());
                event.setCancelled(true);
            }
        }, plugin, true);
    }

    @Nullable
    public static String getClanChatShortcutMessage(@NotNull String message) {
        int shortcutIndex = 0;
        while (shortcutIndex + 1 < message.length() && isColorCode(message.charAt(shortcutIndex),
                message.charAt(shortcutIndex + 1))) {
            shortcutIndex += 2;
        }

        if (shortcutIndex >= message.length() || message.charAt(shortcutIndex) != '@') {
            return null;
        }

        String content = message.substring(shortcutIndex + 1);
        if (content.trim().isEmpty()) {
            return null;
        }

        return message.substring(0, shortcutIndex) + content;
    }

    private static boolean isColorCode(char marker, char code) {
        return (marker == ChatColor.COLOR_CHAR || marker == '&')
                && "0123456789AaBbCcDdEeFfKkLlMmNnOoRrXx".indexOf(code) >= 0;
    }
}

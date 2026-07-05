package net.sacredlabyrinth.phaed.simpleclans.utils;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.DISCORDCHAT_DEBUG;

public final class DiscordSyncLogger {

    private static final String PREFIX = "[DiscordSync] ";

    private DiscordSyncLogger() {
    }

    public static void debug(SimpleClans plugin, String message) {
        SettingsManager settings = plugin.getSettingsManager();
        if (settings != null && settings.is(DISCORDCHAT_DEBUG)) {
            plugin.getLogger().info(PREFIX + message);
        }
    }

    public static void warn(SimpleClans plugin, String message) {
        plugin.getLogger().warning(PREFIX + message);
    }
}

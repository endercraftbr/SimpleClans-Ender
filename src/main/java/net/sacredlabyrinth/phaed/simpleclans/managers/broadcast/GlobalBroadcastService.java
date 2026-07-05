package net.sacredlabyrinth.phaed.simpleclans.managers.broadcast;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;

public final class GlobalBroadcastService {

    private final SettingsManager settings;
    private final ClanManager clanManager;

    public GlobalBroadcastService(SimpleClans plugin) {
        this.settings = plugin.getSettingsManager();
        this.clanManager = plugin.getClanManager();
    }

    public void broadcast(BroadcastType type, String message) {
        if (!settings.isBroadcastEnabled(type)) {
            return;
        }

        clanManager.serverAnnounce(message);
    }
}

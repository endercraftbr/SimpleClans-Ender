package net.sacredlabyrinth.phaed.simpleclans.listeners;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.events.CreateClanEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.DisbandClanEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.PlayerJoinedClanEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.PlayerKickedClanEvent;
import net.sacredlabyrinth.phaed.simpleclans.utils.DiscordSyncLogger;
import org.bukkit.event.EventHandler;

public final class ClanThreadSyncListener extends SCListener {

    public ClanThreadSyncListener(SimpleClans plugin) {
        super(plugin);
    }

    @EventHandler
    public void onClanCreate(CreateClanEvent event) {
        DiscordSyncLogger.debug(plugin, "trigger CreateClan clan=" + event.getClan().getTag());
        plugin.getProxyManager().sendClanThreadSync(event.getClan().getTag());
    }

    @EventHandler
    public void onClanDisband(DisbandClanEvent event) {
        DiscordSyncLogger.debug(plugin, "trigger DisbandClan clan=" + event.getClan().getTag());
        plugin.getProxyManager().sendClanThreadArchive(event.getClan().getTag());
    }

    @EventHandler
    public void onPlayerJoinedClan(PlayerJoinedClanEvent event) {
        DiscordSyncLogger.debug(plugin, "trigger PlayerJoinedClan clan=" + event.getClan().getTag()
                + " player=" + event.getClanPlayer().getName());
        plugin.getProxyManager().sendClanThreadSync(event.getClan().getTag());
    }

    @EventHandler
    public void onPlayerKickedClan(PlayerKickedClanEvent event) {
        DiscordSyncLogger.debug(plugin, "trigger PlayerKickedClan clan=" + event.getClan().getTag()
                + " player=" + event.getClanPlayer().getName());
        plugin.getProxyManager().sendClanThreadSync(event.getClan().getTag());
    }
}

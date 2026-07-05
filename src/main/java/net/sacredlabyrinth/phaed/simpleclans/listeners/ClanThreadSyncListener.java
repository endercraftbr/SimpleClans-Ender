package net.sacredlabyrinth.phaed.simpleclans.listeners;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.events.CreateClanEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.DisbandClanEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.PlayerJoinedClanEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.PlayerKickedClanEvent;
import org.bukkit.event.EventHandler;

public final class ClanThreadSyncListener extends SCListener {

    public ClanThreadSyncListener(SimpleClans plugin) {
        super(plugin);
    }

    @EventHandler
    public void onClanCreate(CreateClanEvent event) {
        plugin.getProxyManager().sendClanThreadSync(event.getClan().getTag());
    }

    @EventHandler
    public void onClanDisband(DisbandClanEvent event) {
        plugin.getProxyManager().sendClanThreadArchive(event.getClan().getTag());
    }

    @EventHandler
    public void onPlayerJoinedClan(PlayerJoinedClanEvent event) {
        plugin.getProxyManager().sendClanThreadSync(event.getClan().getTag());
    }

    @EventHandler
    public void onPlayerKickedClan(PlayerKickedClanEvent event) {
        plugin.getProxyManager().sendClanThreadSync(event.getClan().getTag());
    }
}

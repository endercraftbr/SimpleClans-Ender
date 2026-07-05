package net.sacredlabyrinth.phaed.simpleclans.events;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 *
 * @author NeT32
 */
public class DisbandClanEvent extends Event {

    private static final HandlerList handlers = new HandlerList();
    private final CommandSender sender;
    private final Clan clan;
    private final boolean serverWideAnnounce;

    public DisbandClanEvent(CommandSender sender, Clan clan, boolean serverWideAnnounce) {
        if (sender == null) {
            sender = Bukkit.getConsoleSender();
        }
        this.sender = sender;
        this.clan = clan;
        this.serverWideAnnounce = serverWideAnnounce;
    }

    public Clan getClan() {
        return this.clan;
    }

    public CommandSender getSender() {
        return sender;
    }

    public boolean isServerWideAnnounce() {
        return serverWideAnnounce;
    }

    @Override
    public HandlerList getHandlers() {
        return handlers;
    }

    public static HandlerList getHandlerList() {
        return handlers;
    }
}

package net.sacredlabyrinth.phaed.simpleclans.events;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

/**
 *
 * @author NeT32
 */
public class PlayerKickedClanEvent extends Event {

    private static final HandlerList handlers = new HandlerList();
    private final Clan clan;
    private final ClanPlayer target;
    private final boolean voluntary;

    public PlayerKickedClanEvent(Clan clan, ClanPlayer target) {
        this(clan, target, false);
    }

    public PlayerKickedClanEvent(Clan clan, ClanPlayer target, boolean voluntary) {
        this.clan = clan;
        this.target = target;
        this.voluntary = voluntary;
    }

    public Clan getClan() {
        return this.clan;
    }

    public ClanPlayer getClanPlayer() {
        return this.target;
    }

    /**
     * Whether the player left voluntarily (resign) rather than being expelled.
     */
    public boolean isVoluntary() {
        return voluntary;
    }

    @Override
    public HandlerList getHandlers() {
        return handlers;
    }

    public static HandlerList getHandlerList() {
        return handlers;
    }
}

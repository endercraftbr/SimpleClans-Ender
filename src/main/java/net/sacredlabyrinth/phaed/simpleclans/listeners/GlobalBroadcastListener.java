package net.sacredlabyrinth.phaed.simpleclans.listeners;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.War;
import net.sacredlabyrinth.phaed.simpleclans.events.AllyClanAddEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.AllyClanRemoveEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.CreateClanEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.DisbandClanEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.PlayerJoinedClanEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.PlayerKickedClanEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.RivalClanAddEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.RivalClanRemoveEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.WarEndEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.WarStartEvent;
import net.sacredlabyrinth.phaed.simpleclans.managers.broadcast.BroadcastType;
import net.sacredlabyrinth.phaed.simpleclans.managers.broadcast.GlobalBroadcastService;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

import java.util.List;

public final class GlobalBroadcastListener implements Listener {

    private final GlobalBroadcastService broadcasts;

    public GlobalBroadcastListener(SimpleClans plugin) {
        this.broadcasts = plugin.getGlobalBroadcastService();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onClanCreate(CreateClanEvent event) {
        Clan clan = event.getClan();
        broadcasts.broadcast(BroadcastType.CLAN_CREATED, lang("broadcast.clan.created", clan.getColorTag()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onClanDisband(DisbandClanEvent event) {
        if (!event.isServerWideAnnounce()) {
            return;
        }

        broadcasts.broadcast(BroadcastType.CLAN_DISBANDED,
                lang("broadcast.clan.disbanded", event.getClan().getColorTag()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerJoined(PlayerJoinedClanEvent event) {
        ClanPlayer member = event.getClanPlayer();
        broadcasts.broadcast(BroadcastType.MEMBER_JOINED, lang("broadcast.member.joined",
                member.getName(), event.getClan().getColorTag()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlayerLeft(PlayerKickedClanEvent event) {
        ClanPlayer member = event.getClanPlayer();
        broadcasts.broadcast(BroadcastType.MEMBER_LEFT, lang("broadcast.member.left",
                member.getName(), event.getClan().getColorTag()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRivalryStarted(RivalClanAddEvent event) {
        broadcasts.broadcast(BroadcastType.RIVALRY_STARTED, lang("broadcast.rivalry.started",
                event.getClanFirst().getColorTag(), event.getClanSecond().getColorTag()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onRivalryEnded(RivalClanRemoveEvent event) {
        broadcasts.broadcast(BroadcastType.RIVALRY_ENDED, lang("broadcast.rivalry.ended",
                event.getClanFirst().getColorTag(), event.getClanSecond().getColorTag()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAllianceFormed(AllyClanAddEvent event) {
        broadcasts.broadcast(BroadcastType.ALLIANCE_FORMED, lang("broadcast.alliance.formed",
                event.getClanFirst().getColorTag(), event.getClanSecond().getColorTag()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onAllianceBroken(AllyClanRemoveEvent event) {
        broadcasts.broadcast(BroadcastType.ALLIANCE_BROKEN, lang("broadcast.alliance.broken",
                event.getClanFirst().getColorTag(), event.getClanSecond().getColorTag()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWarStarted(WarStartEvent event) {
        List<Clan> clans = event.getWar().getClans();
        if (clans.size() < 2) {
            return;
        }

        broadcasts.broadcast(BroadcastType.WAR_STARTED, lang("broadcast.war.started",
                clans.get(0).getColorTag(), clans.get(1).getColorTag()));
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWarEnded(WarEndEvent event) {
        War war = event.getWar();
        List<Clan> clans = war.getClans();
        if (clans.size() < 2) {
            return;
        }

        broadcasts.broadcast(BroadcastType.WAR_ENDED, lang("broadcast.war.ended",
                clans.get(0).getColorTag(), clans.get(1).getColorTag()));
    }
}

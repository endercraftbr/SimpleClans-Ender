package net.sacredlabyrinth.phaed.simpleclans.proxy;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.chat.SCMessage;
import org.bukkit.entity.Player;

public interface ProxyManager {

    String getServerName();

    boolean isOnline(String playerName);

    void sendMessage(SCMessage message);

    void sendMessage(String target, String message);

    void sendUpdate(Clan clan);

    void sendUpdate(ClanPlayer cp);

    void sendDelete(Clan clan);

    void sendDelete(ClanPlayer cp);

    default void start() {
    }

    default void stop() {
    }

    default void refreshPresence(Player player) {
    }

    default void sendLeaguePeriodUpdate(String periodSlug) {
    }

    default void sendLeaguePointsUpdate(String periodSlug, String clanTag) {
    }

    default void sendLeagueRewardRunUpdate(String periodSlug) {
    }

    default String getStatus() {
        return "ok";
    }
}

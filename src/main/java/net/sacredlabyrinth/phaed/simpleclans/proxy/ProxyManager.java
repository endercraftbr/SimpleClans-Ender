package net.sacredlabyrinth.phaed.simpleclans.proxy;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.chat.SCMessage;
import org.bukkit.entity.Player;

public interface ProxyManager {

    String TARGET_ALL = "ALL";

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

    default void sendClanThreadSync(String clanTag) {
    }

    default void sendClanThreadRename(String previousClanTag, String clanTag) {
    }

    default void sendClanThreadArchive(String clanTag) {
    }

    default void sendClanThreadChat(String clanTag, String playerUuid, String playerName, String message) {
    }

    default String getStatus() {
        return "ok";
    }
}

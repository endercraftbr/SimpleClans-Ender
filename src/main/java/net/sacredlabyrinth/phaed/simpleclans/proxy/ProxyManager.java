package net.sacredlabyrinth.phaed.simpleclans.proxy;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.chat.SCMessage;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;

public interface ProxyManager {

    String getServerName();

    default String getGroupId() {
        return "";
    }

    boolean isOnline(String playerName);

    default Set<String> getNetworkOnlinePlayers() {
        return Collections.emptySet();
    }

    default UUID getNetworkPlayerUuid(String playerName) {
        return null;
    }

    default void sendInviteRequest(String targetName, String clanTag, String requesterName, String message) {
    }

    void sendMessage(SCMessage message);

    void sendMessage(String target, String message);

    void sendUpdate(Clan clan);

    void sendUpdate(ClanPlayer cp);

    void sendDelete(Clan clan);

    void sendDelete(ClanPlayer cp);

    default boolean hasNetworkSession(UUID uuid) {
        return false;
    }

    default void markNetworkSession(UUID uuid) {
    }

    default void clearNetworkSessionIfOffline(UUID uuid, String playerName) {
    }
}

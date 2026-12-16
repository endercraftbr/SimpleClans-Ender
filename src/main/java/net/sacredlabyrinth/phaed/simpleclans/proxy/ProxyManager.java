package net.sacredlabyrinth.phaed.simpleclans.proxy;

import net.sacredlabyrinth.phaed.simpleclans.chat.SCMessage;
import net.sacredlabyrinth.phaed.simpleclans.VoteResult;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

public interface ProxyManager {

    String TARGET_ALL = "ALL";

    String getServerName();

    boolean isOnline(String playerName);

    void sendMessage(SCMessage message);

    void sendMessage(String target, String message);

    default void start() {
    }

    default void stop() {
    }

    default void refreshPresence(Player player) {
    }

    default void removePresence(Player player) {
    }

    default boolean isPresentInInstanceGroup(Player player) {
        return false;
    }

    default Collection<NetworkPlayerRef> getOnlinePlayers() {
        Collection<? extends Player> players = org.bukkit.Bukkit.getOnlinePlayers();
        Collection<NetworkPlayerRef> refs = new ArrayList<>(players.size());
        for (Player player : players) {
            refs.add(new NetworkPlayerRef(player.getUniqueId(), player.getName(), getServerName()));
        }
        return Collections.unmodifiableCollection(refs);
    }

    default Optional<NetworkPlayerRef> findOnlinePlayer(String playerName) {
        for (NetworkPlayerRef player : getOnlinePlayers()) {
            if (player.getName().equalsIgnoreCase(playerName)) {
                return Optional.of(player);
            }
        }
        return Optional.empty();
    }

    default CompletableFuture<NetworkActionStatus> checkPlayerPermission(NetworkPlayerRef player,
                                                                          String permission) {
        Player local = org.bukkit.Bukkit.getPlayer(player.getUuid());
        if (local == null) {
            return CompletableFuture.completedFuture(NetworkActionStatus.OFFLINE);
        }
        return CompletableFuture.completedFuture(local.hasPermission(permission)
                ? NetworkActionStatus.ALLOWED : NetworkActionStatus.DENIED);
    }

    default CompletableFuture<Boolean> createNetworkInvite(NetworkClanInvite invite, int ttlSeconds) {
        return CompletableFuture.completedFuture(false);
    }

    default CompletableFuture<Boolean> activateNetworkInvite(NetworkClanInvite invite) {
        return CompletableFuture.completedFuture(false);
    }

    default CompletableFuture<Optional<NetworkClanInvite>> findNetworkInvite(UUID targetUuid) {
        return CompletableFuture.completedFuture(Optional.empty());
    }

    default CompletableFuture<Optional<NetworkClanInvite>> consumeNetworkInvite(UUID targetUuid) {
        return CompletableFuture.completedFuture(Optional.empty());
    }

    default CompletableFuture<Boolean> cancelNetworkInvite(UUID targetUuid) {
        return CompletableFuture.completedFuture(false);
    }

    default boolean supportsNetworkRequests() {
        return false;
    }

    default CompletableFuture<Boolean> createPromoteRequest(NetworkPromoteRequest request, int ttlSeconds) {
        return CompletableFuture.completedFuture(false);
    }

    default CompletableFuture<Optional<NetworkPromoteRequest>> findPromoteRequest(String clanTag) {
        return CompletableFuture.completedFuture(Optional.empty());
    }

    default CompletableFuture<Optional<NetworkPromoteVoteResult>> votePromoteRequest(
            String clanTag, UUID voterUuid, VoteResult vote) {
        return CompletableFuture.completedFuture(Optional.empty());
    }

    default CompletableFuture<Boolean> completePromoteRequest(NetworkPromoteRequest request) {
        return CompletableFuture.completedFuture(false);
    }

    default void sendLeaguePeriodUpdate(String periodSlug) {
    }

    default void sendLeaguePointsUpdate(String periodSlug, String groupId, long clanId) {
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

package net.sacredlabyrinth.phaed.simpleclans.utils;

import net.luckperms.api.LuckPermsProvider;
import net.luckperms.api.model.user.User;
import net.luckperms.api.node.NodeType;
import org.bukkit.Bukkit;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Network mutes are issued on the proxy, which flags the player with the LuckPerms group "muted".
 * The group node is read directly so that wildcard permissions (group.*) never count as muted.
 */
public final class NetworkMute {

    private static final String MUTE_GROUP = "muted";

    private NetworkMute() {
    }

    public static boolean isMuted(@NotNull UUID playerUuid) {
        if (Bukkit.getPluginManager().getPlugin("LuckPerms") == null) {
            return false;
        }
        User user = LuckPermsProvider.get().getUserManager().getUser(playerUuid);
        return user != null && user.getNodes(NodeType.INHERITANCE).stream()
                .anyMatch(node -> node.getValue() && !node.hasExpired()
                        && MUTE_GROUP.equalsIgnoreCase(node.getGroupName()));
    }
}

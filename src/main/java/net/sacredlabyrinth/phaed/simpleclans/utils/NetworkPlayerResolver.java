package net.sacredlabyrinth.phaed.simpleclans.utils;

import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.proxy.ProxyManager;
import net.sacredlabyrinth.phaed.simpleclans.uuid.UUIDMigration;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class NetworkPlayerResolver {

    private NetworkPlayerResolver() {
    }

    public static boolean isNetworkOnline(@NotNull String playerName) {
        return SimpleClans.getInstance().getProxyManager().isOnline(playerName);
    }

    public static @NotNull Set<String> getNetworkOnlineNames() {
        ProxyManager proxy = SimpleClans.getInstance().getProxyManager();
        Set<String> names = new HashSet<>(proxy.getNetworkOnlinePlayers());
        for (Player player : Bukkit.getOnlinePlayers()) {
            names.add(player.getName());
        }
        return names;
    }

    public static @NotNull Collection<String> getNetworkOnlineNamesWithoutClan() {
        ClanManager clanManager = SimpleClans.getInstance().getClanManager();
        Collection<String> names = new ArrayList<>();
        for (String name : getNetworkOnlineNames()) {
            ClanPlayer cp = clanManager.getAnyClanPlayer(name);
            if (cp == null || cp.getClan() == null) {
                names.add(name);
            }
        }
        return names;
    }

    @Nullable
    public static ClanPlayer resolveClanPlayer(@NotNull String playerName) {
        ClanManager clanManager = SimpleClans.getInstance().getClanManager();
        ClanPlayer cp = clanManager.getAnyClanPlayer(playerName);
        if (cp != null) {
            return cp;
        }

        Player local = Bukkit.getPlayerExact(playerName);
        if (local != null) {
            return clanManager.getCreateClanPlayer(local.getUniqueId());
        }

        if (!isNetworkOnline(playerName)) {
            return null;
        }

        UUID uuid = SimpleClans.getInstance().getProxyManager().getNetworkPlayerUuid(playerName);
        if (uuid == null) {
            uuid = UUIDMigration.resolvePlayerUuid(playerName);
        }
        if (uuid == null) {
            return null;
        }
        return clanManager.getCreateClanPlayer(uuid);
    }

    @Nullable
    public static Player toLocalPlayerOrNull(@NotNull ClanPlayer clanPlayer) {
        return clanPlayer.toPlayer();
    }
}

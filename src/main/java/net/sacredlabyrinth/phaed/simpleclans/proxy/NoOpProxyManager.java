package net.sacredlabyrinth.phaed.simpleclans.proxy;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.chat.SCMessage;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public final class NoOpProxyManager implements ProxyManager {

    private final String serverName;

    public NoOpProxyManager(@NotNull String serverName) {
        this.serverName = serverName.trim().isEmpty() ? "local" : serverName;
    }

    @Override
    public String getServerName() {
        return serverName;
    }

    @Override
    public boolean isOnline(String playerName) {
        return Bukkit.getPlayerExact(playerName) != null;
    }

    @Override
    public void sendMessage(SCMessage message) {
    }

    @Override
    public void sendMessage(String target, String message) {
        if (ProxyManager.TARGET_ALL.equals(target)) {
            Bukkit.getOnlinePlayers().forEach(player -> player.sendMessage(message));
            return;
        }
        Player player = Bukkit.getPlayerExact(target);
        if (player != null) {
            player.sendMessage(message);
        }
    }

    @Override
    public void sendUpdate(Clan clan) {
    }

    @Override
    public void sendUpdate(ClanPlayer cp) {
    }

    @Override
    public void sendDelete(Clan clan) {
    }

    @Override
    public void sendDelete(ClanPlayer cp) {
    }

    @Override
    public String getStatus() {
        return "local";
    }
}

package net.sacredlabyrinth.phaed.simpleclans.proxy.listeners;

import net.sacredlabyrinth.phaed.simpleclans.proxy.RedisManager;
import org.bukkit.Bukkit;

public class Broadcast extends MessageListener {

    public Broadcast(RedisManager redis) {
        super(redis);
    }

    @Override
    public void accept(String payload) {
        Bukkit.getOnlinePlayers().forEach(p -> p.sendMessage(payload));
    }

}

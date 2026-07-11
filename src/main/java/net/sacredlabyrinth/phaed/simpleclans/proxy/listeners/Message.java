package net.sacredlabyrinth.phaed.simpleclans.proxy.listeners;

import net.sacredlabyrinth.phaed.simpleclans.proxy.PrivateMessagePayload;
import net.sacredlabyrinth.phaed.simpleclans.proxy.RedisManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public class Message extends MessageListener {

    public Message(RedisManager redis) {
        super(redis);
    }

    @Override
    public void accept(String payload) {
        PrivateMessagePayload privateMessage = getGson().fromJson(payload, PrivateMessagePayload.class);
        if (privateMessage == null) {
            return;
        }
        Player player = Bukkit.getPlayerExact(privateMessage.getTarget());
        if (player != null) {
            player.sendMessage(privateMessage.getMessage());
        }
    }

}

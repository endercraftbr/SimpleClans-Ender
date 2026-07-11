package net.sacredlabyrinth.phaed.simpleclans.proxy.listeners;

import net.sacredlabyrinth.phaed.simpleclans.chat.SCMessage;
import net.sacredlabyrinth.phaed.simpleclans.proxy.RedisManager;

public class Chat extends MessageListener {

    public Chat(RedisManager redis) {
        super(redis);
    }

    @Override
    public void accept(String payload) {
        SCMessage message = getGson().fromJson(payload, SCMessage.class);
        if (message == null || message.getSender() == null || message.getSender().getClan() == null) {
            return;
        }
        redis.getPlugin().getChatManager().processChat(message);
    }

}

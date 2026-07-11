package net.sacredlabyrinth.phaed.simpleclans.proxy.listeners;

import com.google.gson.Gson;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.proxy.RedisManager;

public abstract class MessageListener {

    protected final RedisManager redis;

    public MessageListener(RedisManager redis) {
        this.redis = redis;
    }

    public abstract void accept(String payload);

    protected ClanManager getClanManager() {
        return redis.getPlugin().getClanManager();
    }

    protected Gson getGson() {
        return redis.getGson();
    }

}

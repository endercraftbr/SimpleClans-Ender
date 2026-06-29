package net.sacredlabyrinth.phaed.simpleclans.proxy.redis;

import net.sacredlabyrinth.phaed.simpleclans.proxy.RedisManager;
import redis.clients.jedis.JedisPubSub;

public final class RedisSubscriber extends JedisPubSub {

    private final RedisManager manager;
    private final RedisSyncCodec codec;

    public RedisSubscriber(RedisManager manager, RedisSyncCodec codec) {
        this.manager = manager;
        this.codec = codec;
    }

    @Override
    public void onMessage(String channel, String payload) {
        RedisSyncMessage message = codec.decode(payload);
        if (message != null) {
            manager.handleMessage(message);
        }
    }
}

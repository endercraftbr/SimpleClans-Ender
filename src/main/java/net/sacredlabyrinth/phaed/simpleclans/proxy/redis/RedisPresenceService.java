package net.sacredlabyrinth.phaed.simpleclans.proxy.redis;

import org.bukkit.entity.Player;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;

import java.util.Collection;
import java.util.Locale;

public final class RedisPresenceService {

    private final JedisPool pool;
    private final String prefix;
    private final String serverId;
    private final int ttlSeconds;

    public RedisPresenceService(JedisPool pool, String prefix, String serverId, int ttlSeconds) {
        this.pool = pool;
        this.prefix = prefix;
        this.serverId = serverId;
        this.ttlSeconds = ttlSeconds;
    }

    public void refresh(Player player) {
        try (Jedis jedis = pool.getResource()) {
            jedis.setex(key(player.getName()), ttlSeconds,
                    serverId + "|" + player.getUniqueId() + "|" + System.currentTimeMillis());
        }
    }

    public void refreshAll(Collection<? extends Player> players) {
        try (Jedis jedis = pool.getResource()) {
            for (Player player : players) {
                jedis.setex(key(player.getName()), ttlSeconds,
                        serverId + "|" + player.getUniqueId() + "|" + System.currentTimeMillis());
            }
        }
    }

    public boolean isPresent(String playerName) {
        try (Jedis jedis = pool.getResource()) {
            return jedis.exists(key(playerName));
        }
    }

    private String key(String playerName) {
        return prefix + ":" + playerName.toLowerCase(Locale.ROOT);
    }
}

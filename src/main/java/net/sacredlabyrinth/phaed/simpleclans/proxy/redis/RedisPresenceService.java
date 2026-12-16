package net.sacredlabyrinth.phaed.simpleclans.proxy.redis;

import org.bukkit.entity.Player;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;

import net.sacredlabyrinth.phaed.simpleclans.proxy.NetworkPlayerRef;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class RedisPresenceService {

    private final JedisPool pool;
    private final String prefix;
    private final String groupId;
    private final String serverId;
    private final int ttlSeconds;

    public RedisPresenceService(JedisPool pool, String prefix, String groupId, String serverId, int ttlSeconds) {
        this.pool = pool;
        this.prefix = prefix;
        this.groupId = groupId;
        this.serverId = serverId;
        this.ttlSeconds = ttlSeconds;
    }

    public void refresh(Player player) {
        refresh(new NetworkPlayerRef(player.getUniqueId(), player.getName(), serverId));
    }

    public void refresh(NetworkPlayerRef player) {
        try (Jedis jedis = pool.getResource()) {
            jedis.setex(playerKey(prefix, groupId, player.getName()), ttlSeconds,
                    encode(player, System.currentTimeMillis()));
            jedis.sadd(indexKey(prefix, groupId), player.getName().toLowerCase(Locale.ROOT));
        }
    }

    public void refreshAll(Collection<? extends Player> players) {
        try (Jedis jedis = pool.getResource()) {
            for (Player player : players) {
                NetworkPlayerRef ref = new NetworkPlayerRef(player.getUniqueId(), player.getName(), serverId);
                jedis.setex(playerKey(prefix, groupId, player.getName()), ttlSeconds,
                        encode(ref, System.currentTimeMillis()));
                jedis.sadd(indexKey(prefix, groupId), player.getName().toLowerCase(Locale.ROOT));
            }
        }
    }

    public List<NetworkPlayerRef> snapshot() {
        try (Jedis jedis = pool.getResource()) {
            Set<String> names = jedis.smembers(indexKey(prefix, groupId));
            if (names == null || names.isEmpty()) {
                return Collections.emptyList();
            }
            List<NetworkPlayerRef> result = new ArrayList<>(names.size());
            for (String name : names) {
                String payload = jedis.get(playerKey(prefix, groupId, name));
                NetworkPlayerRef ref = decode(payload);
                if (ref == null) {
                    jedis.srem(indexKey(prefix, groupId), name);
                } else {
                    result.add(ref);
                }
            }
            return result;
        }
    }

    public Optional<NetworkPlayerRef> findPresence(String playerName) {
        try (Jedis jedis = pool.getResource()) {
            String payload = jedis.get(playerKey(prefix, groupId, playerName));
            return Optional.ofNullable(decode(payload));
        }
    }

    public void remove(Player player) {
        String expectedPrefix = "v2|" + serverId + "|" + player.getUniqueId() + "|";
        String normalizedName = player.getName().toLowerCase(Locale.ROOT);
        String script = "local value=redis.call('get',KEYS[1]);"
                + "if value and string.sub(value,1,string.len(ARGV[1]))==ARGV[1] then "
                + "redis.call('del',KEYS[1]);redis.call('srem',KEYS[2],ARGV[2]);return 1 end;return 0";
        try (Jedis jedis = pool.getResource()) {
            jedis.eval(script,
                    java.util.Arrays.asList(playerKey(prefix, groupId, normalizedName), indexKey(prefix, groupId)),
                    java.util.Arrays.asList(expectedPrefix, normalizedName));
        }
    }

    static String playerKey(String prefix, String groupId, String playerName) {
        return prefix + ":v2:" + groupId + ":player:" + playerName.toLowerCase(Locale.ROOT);
    }

    static String indexKey(String prefix, String groupId) {
        return prefix + ":v2:" + groupId + ":players";
    }

    static String encode(NetworkPlayerRef player, long timestamp) {
        return "v2|" + player.getServerId() + "|" + player.getUuid() + "|" + player.getName() + "|" + timestamp;
    }

    static NetworkPlayerRef decode(String payload) {
        if (payload == null) {
            return null;
        }
        String[] parts = payload.split("\\|", 5);
        if (parts.length != 5 || !"v2".equals(parts[0])) {
            return null;
        }
        try {
            Long.parseLong(parts[4]);
            return new NetworkPlayerRef(UUID.fromString(parts[2]), parts[3], parts[1]);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}

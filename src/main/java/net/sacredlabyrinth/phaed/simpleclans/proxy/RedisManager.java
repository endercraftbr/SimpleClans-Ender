package net.sacredlabyrinth.phaed.simpleclans.proxy;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.chat.SCMessage;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField;
import net.sacredlabyrinth.phaed.simpleclans.proxy.adapters.ClanPlayerListAdapter;
import net.sacredlabyrinth.phaed.simpleclans.proxy.adapters.ClanPlayerTypeAdapterFactory;
import net.sacredlabyrinth.phaed.simpleclans.proxy.adapters.ConfigurationSerializableAdapter;
import net.sacredlabyrinth.phaed.simpleclans.proxy.adapters.SCMessageAdapter;
import net.sacredlabyrinth.phaed.simpleclans.proxy.listeners.Broadcast;
import net.sacredlabyrinth.phaed.simpleclans.proxy.listeners.Chat;
import net.sacredlabyrinth.phaed.simpleclans.proxy.listeners.DeleteClan;
import net.sacredlabyrinth.phaed.simpleclans.proxy.listeners.DeleteClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.proxy.listeners.Message;
import net.sacredlabyrinth.phaed.simpleclans.proxy.listeners.MessageListener;
import net.sacredlabyrinth.phaed.simpleclans.proxy.listeners.UpdateClan;
import net.sacredlabyrinth.phaed.simpleclans.proxy.listeners.UpdateClanPlayer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.NotNull;
import redis.clients.jedis.DefaultJedisClientConfig;
import redis.clients.jedis.HostAndPort;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.JedisPoolConfig;
import redis.clients.jedis.JedisPubSub;
import redis.clients.jedis.params.ScanParams;
import redis.clients.jedis.resps.ScanResult;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.debug;

public final class RedisManager implements ProxyManager, Listener {

    private static final String CHANNEL_PREFIX = "simpleclans:";
    private static final String UPDATE_CLAN = "UpdateClan";
    private static final String UPDATE_CLANPLAYER = "UpdateClanPlayer";
    private static final String DELETE_CLAN = "DeleteClan";
    private static final String DELETE_CLANPLAYER = "DeleteClanPlayer";
    private static final String CHAT = "Chat";
    private static final String BROADCAST = "Broadcast";
    private static final String MESSAGE = "Message";
    private static final String INVITE_REQUEST = "InviteRequest";
    private static final String ONLINE_KEY_PREFIX = "simpleclans:online:";
    private static final String BB_SESSION_KEY_PREFIX = "simpleclans:bb-session:";
    private static final int ONLINE_TTL_SECONDS = 90;
    private static final int BB_SESSION_TTL_SECONDS = 86400;
    private static final long HEARTBEAT_TICKS = 30L * 20L;
    private static final long CACHE_REFRESH_TICKS = 60L * 20L;

    private final SimpleClans plugin;
    private final Gson gson;
    private final Map<String, MessageListener> handlers = new HashMap<>();
    private final Set<String> networkOnlinePlayers = Collections.synchronizedSet(new HashSet<>());
    private final Map<String, UUID> networkOnlinePlayerUuids = new ConcurrentHashMap<>();

    private JedisPool jedisPool;
    private JedisPubSub subscriber;
    private Thread subscribeThread;
    private BukkitTask heartbeatTask;
    private BukkitTask cacheRefreshTask;
    private boolean enabled;
    private String serverName = "";
    private String groupId = "";

    public RedisManager(SimpleClans plugin) {
        this.plugin = plugin;
        groupId = plugin.getSettingsManager().getString(ConfigField.SYNC_INSTANCE_GROUP_ID).trim();
        gson = new GsonBuilder().registerTypeAdapterFactory(new ClanPlayerTypeAdapterFactory(plugin))
                .registerTypeAdapterFactory(new ConfigurationSerializableAdapter())
                .registerTypeAdapter(ClanPlayerListAdapter.getType(), new ClanPlayerListAdapter(plugin))
                .registerTypeAdapter(SCMessage.class, new SCMessageAdapter(plugin))
                .create();

        handlers.put(channelName(UPDATE_CLAN), new UpdateClan(this));
        handlers.put(channelName(UPDATE_CLANPLAYER), new UpdateClanPlayer(this));
        handlers.put(channelName(DELETE_CLAN), new DeleteClan(this));
        handlers.put(channelName(DELETE_CLANPLAYER), new DeleteClanPlayer(this));
        handlers.put(channelName(CHAT), new Chat(this));
        handlers.put(channelName(BROADCAST), new Broadcast(this));
        handlers.put(channelName(MESSAGE), new Message(this));
        handlers.put(channelName(INVITE_REQUEST), new net.sacredlabyrinth.phaed.simpleclans.proxy.listeners.InviteRequest(this));

        if (!plugin.getSettingsManager().is(ConfigField.SYNC_ENABLED)) {
            return;
        }

        serverName = plugin.getSettingsManager().getString(ConfigField.SYNC_SERVER_NAME).trim();
        if (groupId.isEmpty()) {
            groupId = plugin.getSettingsManager().getString(ConfigField.SYNC_INSTANCE_GROUP_ID).trim();
        }
        if (serverName.isEmpty()) {
            plugin.getLogger().warning("Redis sync is enabled but server-name is empty in sync.yml");
            return;
        }
        if (groupId.isEmpty()) {
            plugin.getLogger().warning("Redis sync is enabled but instance.group-id is empty in sync.yml");
            return;
        }

        try {
            connect();
            startSubscriber();
            Bukkit.getPluginManager().registerEvents(this, plugin);
            heartbeatTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
                List<Player> online = new ArrayList<>(Bukkit.getOnlinePlayers());
                Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> writeOnlineSet(online));
            }, 0L, HEARTBEAT_TICKS);
            cacheRefreshTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, this::refreshNetworkOnlineCache, 0L, CACHE_REFRESH_TICKS);
            enabled = true;
            plugin.getLogger().info("Redis sync enabled for server: " + serverName);
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to start Redis sync", ex);
        }
    }

    private void connect() {
        String host = plugin.getSettingsManager().getString(ConfigField.SYNC_REDIS_HOST);
        int port = plugin.getSettingsManager().getInt(ConfigField.SYNC_REDIS_PORT);
        String password = plugin.getSettingsManager().getString(ConfigField.SYNC_REDIS_PASSWORD);
        int database = plugin.getSettingsManager().getInt(ConfigField.SYNC_REDIS_DATABASE);
        int timeout = plugin.getSettingsManager().getInt(ConfigField.SYNC_REDIS_TIMEOUT);
        boolean ssl = plugin.getSettingsManager().is(ConfigField.SYNC_REDIS_SSL);

        JedisPoolConfig poolConfig = new JedisPoolConfig();
        DefaultJedisClientConfig.Builder clientConfig = DefaultJedisClientConfig.builder()
                .database(database)
                .connectionTimeoutMillis(timeout)
                .socketTimeoutMillis(timeout)
                .ssl(ssl);
        if (password != null && !password.isEmpty()) {
            clientConfig.password(password);
        }
        jedisPool = new JedisPool(poolConfig, new HostAndPort(host, port), clientConfig.build());
        try (Jedis jedis = jedisPool.getResource()) {
            jedis.ping();
        }
    }

    private void startSubscriber() {
        String[] channels = handlers.keySet().toArray(new String[0]);
        subscriber = new JedisPubSub() {
            @Override
            public void onMessage(String channel, String message) {
                handleIncoming(channel, message);
            }
        };
        subscribeThread = new Thread(() -> {
            try (Jedis jedis = new Jedis(
                    plugin.getSettingsManager().getString(ConfigField.SYNC_REDIS_HOST),
                    plugin.getSettingsManager().getInt(ConfigField.SYNC_REDIS_PORT),
                    DefaultJedisClientConfig.builder()
                            .database(plugin.getSettingsManager().getInt(ConfigField.SYNC_REDIS_DATABASE))
                            .connectionTimeoutMillis(plugin.getSettingsManager().getInt(ConfigField.SYNC_REDIS_TIMEOUT))
                            .socketTimeoutMillis(plugin.getSettingsManager().getInt(ConfigField.SYNC_REDIS_TIMEOUT))
                            .ssl(plugin.getSettingsManager().is(ConfigField.SYNC_REDIS_SSL))
                            .password(emptyToNull(plugin.getSettingsManager().getString(ConfigField.SYNC_REDIS_PASSWORD)))
                            .build())) {
                jedis.subscribe(subscriber, channels);
            } catch (Exception ex) {
                if (enabled) {
                    plugin.getLogger().log(Level.SEVERE, "Redis subscriber disconnected", ex);
                }
            }
        }, "SimpleClans-Redis-Subscribe");
        subscribeThread.setDaemon(true);
        subscribeThread.start();
    }

    private void handleIncoming(String channel, String rawMessage) {
        SyncEnvelope envelope;
        try {
            envelope = gson.fromJson(rawMessage, SyncEnvelope.class);
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Invalid sync envelope on channel " + channel, ex);
            return;
        }
        if (envelope == null || envelope.getData() == null) {
            return;
        }
        if (serverName.equals(envelope.getServer())) {
            return;
        }
        if (!isServerAllowed(envelope.getServer())) {
            debug(String.format("Server not allowed: %s", envelope.getServer()));
            return;
        }
        if (channelName(CHAT).equals(channel) && !isSameGroup(envelope)) {
            debug(String.format("Chat group not allowed: %s", envelope.getGroupId()));
            return;
        }

        MessageListener listener = handlers.get(channel);
        if (listener == null) {
            return;
        }

        Bukkit.getScheduler().runTask(plugin, () -> listener.accept(envelope.getData()));
    }

    private boolean isServerAllowed(@NotNull String originServer) {
        List<String> servers = plugin.getSettingsManager().getStringList(ConfigField.SYNC_SERVERS);
        if (servers.isEmpty()) {
            return true;
        }
        return servers.contains(originServer);
    }

    private boolean isSameGroup(@NotNull SyncEnvelope envelope) {
        String originGroupId = envelope.getGroupId();
        if (originGroupId == null || originGroupId.isEmpty()) {
            return true;
        }
        if (groupId.isEmpty()) {
            return true;
        }
        return groupId.equals(originGroupId);
    }

    private void publish(String channelSuffix, String data) {
        if (!enabled) {
            return;
        }
        SyncEnvelope envelope = new SyncEnvelope(serverName, groupId, data);
        String channel = channelName(channelSuffix);
        try (Jedis jedis = jedisPool.getResource()) {
            jedis.publish(channel, gson.toJson(envelope));
            debug(String.format("Published to %s from %s", channel, serverName));
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to publish Redis message on " + channel, ex);
        }
    }

    private static String channelName(String suffix) {
        return CHANNEL_PREFIX + suffix;
    }

    @Override
    public String getServerName() {
        return serverName;
    }

    @Override
    public String getGroupId() {
        return groupId;
    }

    @Override
    public Set<String> getNetworkOnlinePlayers() {
        if (!enabled) {
            return Collections.emptySet();
        }
        synchronized (networkOnlinePlayers) {
            return Collections.unmodifiableSet(new HashSet<>(networkOnlinePlayers));
        }
    }

    @Override
    public UUID getNetworkPlayerUuid(String playerName) {
        if (playerName == null || playerName.isEmpty()) {
            return null;
        }
        Player local = Bukkit.getPlayerExact(playerName);
        if (local != null) {
            return local.getUniqueId();
        }
        return networkOnlinePlayerUuids.get(playerName.toLowerCase(Locale.ROOT));
    }

    @Override
    public boolean isOnline(String playerName) {
        if (Bukkit.getOnlinePlayers().stream().anyMatch(player -> player.getName().equals(playerName))) {
            return true;
        }
        return networkOnlinePlayers.contains(playerName);
    }

    @Override
    public boolean hasNetworkSession(UUID uuid) {
        if (!enabled || uuid == null || groupId.isEmpty()) {
            return false;
        }
        try (Jedis jedis = jedisPool.getResource()) {
            return jedis.exists(networkSessionKey(uuid));
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to check network session in Redis", ex);
            return false;
        }
    }

    @Override
    public void markNetworkSession(UUID uuid) {
        if (!enabled || uuid == null || groupId.isEmpty()) {
            return;
        }
        try (Jedis jedis = jedisPool.getResource()) {
            String key = networkSessionKey(uuid);
            jedis.set(key, "1");
            jedis.expire(key, BB_SESSION_TTL_SECONDS);
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to mark network session in Redis", ex);
        }
    }

    @Override
    public void clearNetworkSessionIfOffline(UUID uuid, String playerName) {
        if (!enabled || uuid == null || groupId.isEmpty() || playerName == null || playerName.isEmpty()) {
            return;
        }
        try (Jedis jedis = jedisPool.getResource()) {
            if (isPlayerOnlineInGroup(jedis, playerName)) {
                return;
            }
            jedis.del(networkSessionKey(uuid));
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to clear network session in Redis", ex);
        }
    }

    @Override
    public void sendMessage(SCMessage message) {
        publish(CHAT, gson.toJson(message));
    }

    @Override
    public void sendMessage(@NotNull String target, @NotNull String message) {
        if (message.isEmpty()) {
            return;
        }

        if ("ALL".equals(target)) {
            Bukkit.getOnlinePlayers().forEach(p -> p.sendMessage(message));
            publish(BROADCAST, message);
            return;
        }

        Player player = Bukkit.getPlayerExact(target);
        if (player != null) {
            player.sendMessage(message);
            return;
        }

        publish(MESSAGE, gson.toJson(new PrivateMessagePayload(target, message)));
    }

    @Override
    public void sendInviteRequest(String targetName, String clanTag, String requesterName, String message) {
        if (!enabled) {
            return;
        }
        InviteRequestPayload payload = new InviteRequestPayload(targetName, clanTag, requesterName, message);
        publish(INVITE_REQUEST, gson.toJson(payload));
    }

    @Override
    public void sendDelete(Clan clan) {
        publish(DELETE_CLAN, clan.getTag());
    }

    @Override
    public void sendDelete(ClanPlayer cp) {
        publish(DELETE_CLANPLAYER, cp.getUniqueId().toString());
    }

    @Override
    public void sendUpdate(Clan clan) {
        publish(UPDATE_CLAN, gson.toJson(clan));
    }

    @Override
    public void sendUpdate(ClanPlayer cp) {
        publish(UPDATE_CLANPLAYER, gson.toJson(cp));
    }

    public SimpleClans getPlugin() {
        return plugin;
    }

    public Gson getGson() {
        return gson;
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        if (!enabled) {
            return;
        }
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> addOnlinePlayer(player));
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (!enabled) {
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> removeOnlinePlayer(event.getPlayer()));
    }

    private void removeOnlinePlayer(Player player) {
        try (Jedis jedis = jedisPool.getResource()) {
            jedis.srem(onlineKey(), player.getName());
            jedis.expire(onlineKey(), ONLINE_TTL_SECONDS);
            jedis.hdel(onlineUuidKey(), player.getName().toLowerCase(Locale.ROOT));
            jedis.expire(onlineUuidKey(), ONLINE_TTL_SECONDS);
            if (!isPlayerOnlineInGroup(jedis, player.getName())) {
                jedis.del(networkSessionKey(player.getUniqueId()));
            }
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to remove online player from Redis", ex);
        }
    }

    private boolean isPlayerOnlineInGroup(Jedis jedis, String playerName) {
        for (String server : resolveServersToQuery(jedis)) {
            Set<String> members = jedis.smembers(onlineKeyPrefixForGroup() + server);
            if (members != null && members.contains(playerName)) {
                return true;
            }
        }
        return false;
    }

    private String networkSessionKey(UUID uuid) {
        return BB_SESSION_KEY_PREFIX + groupId + ":" + uuid;
    }

    private void addOnlinePlayer(Player player) {
        try (Jedis jedis = jedisPool.getResource()) {
            String key = onlineKey();
            jedis.sadd(key, player.getName());
            jedis.expire(key, ONLINE_TTL_SECONDS);
            jedis.hset(onlineUuidKey(), player.getName().toLowerCase(Locale.ROOT), player.getUniqueId().toString());
            jedis.expire(onlineUuidKey(), ONLINE_TTL_SECONDS);
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to add online player to Redis", ex);
        }
    }

    private void writeOnlineSet(List<Player> online) {
        if (!enabled) {
            return;
        }
        try (Jedis jedis = jedisPool.getResource()) {
            String key = onlineKey();
            String uuidKey = onlineUuidKey();
            jedis.del(key);
            jedis.del(uuidKey);
            if (!online.isEmpty()) {
                jedis.sadd(key, online.stream().map(Player::getName).toArray(String[]::new));
                Map<String, String> uuids = new HashMap<>();
                for (Player player : online) {
                    uuids.put(player.getName().toLowerCase(Locale.ROOT), player.getUniqueId().toString());
                }
                jedis.hset(uuidKey, uuids);
            }
            jedis.expire(key, ONLINE_TTL_SECONDS);
            jedis.expire(uuidKey, ONLINE_TTL_SECONDS);
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to refresh online set in Redis", ex);
        }
    }

    private void refreshNetworkOnlineCache() {
        if (!enabled) {
            return;
        }
        Set<String> players = new HashSet<>();
        Map<String, UUID> uuids = new HashMap<>();
        try (Jedis jedis = jedisPool.getResource()) {
            for (String server : resolveServersToQuery(jedis)) {
                Set<String> members = jedis.smembers(onlineKeyPrefixForGroup() + server);
                if (members != null) {
                    players.addAll(members);
                }
                Map<String, String> serverUuids = jedis.hgetAll(onlineUuidKeyPrefixForGroup() + server);
                if (serverUuids != null) {
                    for (Map.Entry<String, String> entry : serverUuids.entrySet()) {
                        try {
                            uuids.put(entry.getKey().toLowerCase(Locale.ROOT), UUID.fromString(entry.getValue()));
                        } catch (IllegalArgumentException ignored) {
                            // skip invalid uuid
                        }
                    }
                }
            }
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to refresh network online cache", ex);
            return;
        }
        networkOnlinePlayers.clear();
        networkOnlinePlayers.addAll(players);
        networkOnlinePlayerUuids.clear();
        networkOnlinePlayerUuids.putAll(uuids);
        debug("Updated network player list");
    }

    private List<String> resolveServersToQuery(Jedis jedis) {
        List<String> configured = plugin.getSettingsManager().getStringList(ConfigField.SYNC_SERVERS);
        List<String> discovered = discoverServersInGroup(jedis);
        if (!configured.isEmpty()) {
            discovered.retainAll(configured);
            if (!configured.contains(serverName)) {
                discovered.add(serverName);
            }
            return discovered.isEmpty() ? Collections.singletonList(serverName) : discovered;
        }
        if (discovered.isEmpty() && !serverName.isEmpty()) {
            discovered.add(serverName);
        }
        return discovered;
    }

    private List<String> discoverServersInGroup(Jedis jedis) {
        List<String> discovered = new ArrayList<>();
        if (groupId.isEmpty()) {
            return discovered;
        }
        String prefix = onlineKeyPrefixForGroup();
        String cursor = ScanParams.SCAN_POINTER_START;
        ScanParams params = new ScanParams().match(prefix + "*").count(100);
        do {
            ScanResult<String> result = jedis.scan(cursor, params);
            for (String key : result.getResult()) {
                String suffix = key.substring(prefix.length());
                if (!suffix.isEmpty()) {
                    discovered.add(suffix);
                }
            }
            cursor = result.getCursor();
        } while (!ScanParams.SCAN_POINTER_START.equals(cursor));
        return discovered;
    }

    private String onlineKeyPrefixForGroup() {
        return ONLINE_KEY_PREFIX + groupId + ":";
    }

    private String onlineKey() {
        return onlineKeyPrefixForGroup() + serverName;
    }

    private String onlineUuidKey() {
        return onlineUuidKeyPrefixForGroup() + serverName;
    }

    private String onlineUuidKeyPrefixForGroup() {
        return "simpleclans:online-uuid:" + groupId + ":";
    }

    public void shutdown() {
        if (!enabled) {
            return;
        }
        enabled = false;
        HandlerList.unregisterAll(this);
        if (heartbeatTask != null) {
            heartbeatTask.cancel();
        }
        if (cacheRefreshTask != null) {
            cacheRefreshTask.cancel();
        }
        if (subscriber != null && subscriber.isSubscribed()) {
            subscriber.unsubscribe();
        }
        if (subscribeThread != null) {
            subscribeThread.interrupt();
        }
        try (Jedis jedis = jedisPool.getResource()) {
            jedis.del(onlineKey());
            jedis.del(onlineUuidKey());
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to clear online set on shutdown", ex);
        }
        if (jedisPool != null) {
            jedisPool.close();
        }
        networkOnlinePlayers.clear();
        networkOnlinePlayerUuids.clear();
    }

    private static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }
}

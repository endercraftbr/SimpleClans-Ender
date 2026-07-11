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
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;
import java.util.stream.Collectors;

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
    private static final String ONLINE_KEY_PREFIX = "simpleclans:online:";
    private static final int ONLINE_TTL_SECONDS = 90;
    private static final long HEARTBEAT_TICKS = 30L * 20L;
    private static final long CACHE_REFRESH_TICKS = 60L * 20L;

    private final SimpleClans plugin;
    private final Gson gson;
    private final Map<String, MessageListener> handlers = new HashMap<>();
    private final Set<String> networkOnlinePlayers = Collections.synchronizedSet(new HashSet<>());

    private JedisPool jedisPool;
    private JedisPubSub subscriber;
    private Thread subscribeThread;
    private BukkitTask heartbeatTask;
    private BukkitTask cacheRefreshTask;
    private boolean enabled;
    private String serverName = "";

    public RedisManager(SimpleClans plugin) {
        this.plugin = plugin;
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

        if (!plugin.getSettingsManager().is(ConfigField.SYNC_ENABLED)) {
            return;
        }

        serverName = plugin.getSettingsManager().getString(ConfigField.SYNC_SERVER_NAME).trim();
        if (serverName.isEmpty()) {
            plugin.getLogger().warning("Redis sync is enabled but server-name is empty in sync.yml");
            return;
        }

        try {
            connect();
            startSubscriber();
            Bukkit.getPluginManager().registerEvents(this, plugin);
            heartbeatTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
                List<String> online = Bukkit.getOnlinePlayers().stream()
                        .map(Player::getName)
                        .collect(Collectors.toList());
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

    private void publish(String channelSuffix, String data) {
        if (!enabled) {
            return;
        }
        SyncEnvelope envelope = new SyncEnvelope(serverName, data);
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
    public boolean isOnline(String playerName) {
        if (Bukkit.getOnlinePlayers().stream().anyMatch(player -> player.getName().equals(playerName))) {
            return true;
        }
        return networkOnlinePlayers.contains(playerName);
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
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> addOnlinePlayer(event.getPlayer().getName()));
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        if (!enabled) {
            return;
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> removeOnlinePlayer(event.getPlayer().getName()));
    }

    private void addOnlinePlayer(String playerName) {
        try (Jedis jedis = jedisPool.getResource()) {
            String key = onlineKey();
            jedis.sadd(key, playerName);
            jedis.expire(key, ONLINE_TTL_SECONDS);
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to add online player to Redis", ex);
        }
    }

    private void removeOnlinePlayer(String playerName) {
        try (Jedis jedis = jedisPool.getResource()) {
            jedis.srem(onlineKey(), playerName);
            jedis.expire(onlineKey(), ONLINE_TTL_SECONDS);
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to remove online player from Redis", ex);
        }
    }

    private void writeOnlineSet(List<String> online) {
        if (!enabled) {
            return;
        }
        try (Jedis jedis = jedisPool.getResource()) {
            String key = onlineKey();
            jedis.del(key);
            if (!online.isEmpty()) {
                jedis.sadd(key, online.toArray(new String[0]));
            }
            jedis.expire(key, ONLINE_TTL_SECONDS);
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to refresh online set in Redis", ex);
        }
    }

    private void refreshNetworkOnlineCache() {
        if (!enabled) {
            return;
        }
        Set<String> players = new HashSet<>();
        try (Jedis jedis = jedisPool.getResource()) {
            for (String server : resolveServersToQuery(jedis)) {
                Set<String> members = jedis.smembers(ONLINE_KEY_PREFIX + server);
                if (members != null) {
                    players.addAll(members);
                }
            }
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to refresh network online cache", ex);
            return;
        }
        networkOnlinePlayers.clear();
        networkOnlinePlayers.addAll(players);
        debug("Updated network player list");
    }

    private List<String> resolveServersToQuery(Jedis jedis) {
        List<String> configured = plugin.getSettingsManager().getStringList(ConfigField.SYNC_SERVERS);
        if (!configured.isEmpty()) {
            return configured;
        }
        List<String> discovered = new ArrayList<>();
        String cursor = ScanParams.SCAN_POINTER_START;
        ScanParams params = new ScanParams().match(ONLINE_KEY_PREFIX + "*").count(100);
        do {
            ScanResult<String> result = jedis.scan(cursor, params);
            for (String key : result.getResult()) {
                discovered.add(key.substring(ONLINE_KEY_PREFIX.length()));
            }
            cursor = result.getCursor();
        } while (!ScanParams.SCAN_POINTER_START.equals(cursor));
        if (discovered.isEmpty() && !serverName.isEmpty()) {
            discovered.add(serverName);
        }
        return discovered;
    }

    private String onlineKey() {
        return ONLINE_KEY_PREFIX + serverName;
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
        } catch (Exception ex) {
            plugin.getLogger().log(Level.WARNING, "Failed to clear online set on shutdown", ex);
        }
        if (jedisPool != null) {
            jedisPool.close();
        }
        networkOnlinePlayers.clear();
    }

    private static String emptyToNull(String value) {
        return value == null || value.isEmpty() ? null : value;
    }
}

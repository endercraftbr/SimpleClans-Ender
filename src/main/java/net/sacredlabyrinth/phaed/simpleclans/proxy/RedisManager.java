package net.sacredlabyrinth.phaed.simpleclans.proxy;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.Helper;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.chat.SCMessage;
import net.sacredlabyrinth.phaed.simpleclans.managers.SyncSettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.proxy.adapters.ClanPlayerListAdapter;
import net.sacredlabyrinth.phaed.simpleclans.proxy.adapters.ClanPlayerTypeAdapterFactory;
import net.sacredlabyrinth.phaed.simpleclans.proxy.adapters.ConfigurationSerializableAdapter;
import net.sacredlabyrinth.phaed.simpleclans.proxy.adapters.SCMessageAdapter;
import net.sacredlabyrinth.phaed.simpleclans.proxy.redis.ClanThreadChatPayload;
import net.sacredlabyrinth.phaed.simpleclans.proxy.redis.RedisPresenceService;
import net.sacredlabyrinth.phaed.simpleclans.proxy.redis.RedisSubscriber;
import net.sacredlabyrinth.phaed.simpleclans.proxy.redis.RedisSyncCodec;
import net.sacredlabyrinth.phaed.simpleclans.proxy.redis.RedisSyncMessage;
import net.sacredlabyrinth.phaed.simpleclans.proxy.redis.RedisSyncMessageType;
import net.sacredlabyrinth.phaed.simpleclans.utils.DiscordSyncLogger;
import net.sacredlabyrinth.phaed.simpleclans.utils.ObjectUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;

import java.net.URI;
import java.util.Collection;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.logging.Level;

public final class RedisManager implements ProxyManager {

    private final SimpleClans plugin;
    private final String serverId;
    private final String channel;
    private final RedisSyncCodec codec;
    private final Gson gson;
    private final Function<String, Player> localPlayerLookup;
    private final Consumer<Runnable> primaryThreadExecutor;
    private final Supplier<Collection<? extends Player>> onlinePlayersSupplier;
    private JedisPool pool;
    private RedisSubscriber subscriber;
    private RedisPresenceService presenceService;
    private BukkitTask presenceTask;
    private volatile String status = "disabled";
    private volatile long lastThreadPublishWarningAt;

    public RedisManager(SimpleClans plugin) {
        this(plugin, Bukkit::getPlayerExact, task -> Bukkit.getScheduler().runTask(plugin, task), Bukkit::getOnlinePlayers);
    }

    RedisManager(SimpleClans plugin, Function<String, Player> localPlayerLookup,
                 Consumer<Runnable> primaryThreadExecutor,
                 Supplier<Collection<? extends Player>> onlinePlayersSupplier) {
        this.plugin = plugin;
        SyncSettingsManager settings = plugin.getSyncSettingsManager();
        this.serverId = settings.getServerId().trim().isEmpty() ? "local" : settings.getServerId().trim();
        this.channel = settings.getRedisChannel();
        this.localPlayerLookup = localPlayerLookup;
        this.primaryThreadExecutor = primaryThreadExecutor;
        this.onlinePlayersSupplier = onlinePlayersSupplier;
        this.gson = new GsonBuilder().registerTypeAdapterFactory(new ClanPlayerTypeAdapterFactory(plugin))
                .registerTypeAdapterFactory(new ConfigurationSerializableAdapter())
                .registerTypeAdapter(ClanPlayerListAdapter.getType(), new ClanPlayerListAdapter(plugin))
                .registerTypeAdapter(SCMessage.class, new SCMessageAdapter(plugin)).setExclusionStrategies()
                .create();
        this.codec = new RedisSyncCodec(gson);
    }

    @Override
    public void start() {
        String uri = plugin.getSyncSettingsManager().getRedisUri();
        if (uri.trim().isEmpty()) {
            degrade("missing redis uri", null);
            return;
        }
        try {
            pool = new JedisPool(URI.create(uri));
            try (Jedis jedis = pool.getResource()) {
                jedis.ping();
            }
            presenceService = new RedisPresenceService(pool, plugin.getSyncSettingsManager().getPresencePrefix(),
                    serverId, plugin.getSyncSettingsManager().getPresenceTtlSeconds());
            subscriber = new RedisSubscriber(this, codec);
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                try (Jedis jedis = pool.getResource()) {
                    jedis.subscribe(subscriber, channel);
                } catch (Exception ex) {
                    degrade("subscriber stopped: " + ex.getMessage(), ex);
                }
            });
            long refreshTicks = Math.max(1, plugin.getSyncSettingsManager().getPresenceRefreshSeconds()) * 20L;
            presenceTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin,
                    () -> runRedisOperation(() -> presenceService.refreshAll(onlinePlayersSupplier.get())),
                    0L, refreshTicks);
            status = "ok";
        } catch (Exception ex) {
            degrade("connection failed: " + ex.getMessage(), ex);
        }
    }

    @Override
    public void stop() {
        if (presenceTask != null) {
            presenceTask.cancel();
            presenceTask = null;
        }
        if (subscriber != null) {
            subscriber.unsubscribe();
            subscriber = null;
        }
        if (pool != null) {
            pool.close();
            pool = null;
        }
        status = "disabled";
    }

    @Override
    public String getServerName() {
        return serverId;
    }

    @Override
    public boolean isOnline(String playerName) {
        if (localPlayerLookup.apply(playerName) != null) {
            return true;
        }
        if (!"ok".equals(status) || presenceService == null) {
            return false;
        }
        try {
            return presenceService.isPresent(playerName);
        } catch (Exception ex) {
            degrade("presence lookup failed: " + ex.getMessage(), ex);
            return false;
        }
    }

    @Override
    public void refreshPresence(Player player) {
        if (!"ok".equals(status) || presenceService == null) {
            return;
        }
        runRedisOperation(() -> presenceService.refresh(player));
    }

    @Override
    public void sendMessage(SCMessage message) {
        publish(newMessage(RedisSyncMessageType.CHAT_MESSAGE).setPayload(gson.toJson(message)));
    }

    @Override
    public void sendMessage(String target, String message) {
        if (message.isEmpty()) {
            return;
        }
        if (ProxyManager.TARGET_ALL.equals(target)) {
            onlinePlayersSupplier.get().forEach(player -> player.sendMessage(message));
            publish(newMessage(RedisSyncMessageType.BROADCAST_MESSAGE).setPayload(message));
            return;
        }
        Player player = localPlayerLookup.apply(target);
        if (player != null) {
            player.sendMessage(message);
            return;
        }
        publish(newMessage(RedisSyncMessageType.PRIVATE_MESSAGE).setPlayerName(target).setPayload(message));
    }

    @Override
    public void sendUpdate(Clan clan) {
        publish(newMessage(RedisSyncMessageType.CLAN_CHANGED).setClanTag(clan.getTag()));
    }

    @Override
    public void sendUpdate(ClanPlayer cp) {
        publish(newMessage(RedisSyncMessageType.CLANPLAYER_CHANGED)
                .setPlayerUuid(cp.getUniqueId().toString())
                .setPlayerName(cp.getName())
                .setClanTag(cp.getTag()));
    }

    @Override
    public void sendDelete(Clan clan) {
        publish(newMessage(RedisSyncMessageType.CLAN_DELETED).setClanTag(clan.getTag()));
    }

    @Override
    public void sendDelete(ClanPlayer cp) {
        publish(newMessage(RedisSyncMessageType.CLANPLAYER_DELETED)
                .setPlayerUuid(cp.getUniqueId().toString())
                .setPlayerName(cp.getName()));
    }

    @Override
    public void sendLeaguePeriodUpdate(String periodSlug) {
        publish(newMessage(RedisSyncMessageType.LEAGUE_PERIOD_CHANGED).setPeriodSlug(periodSlug));
    }

    @Override
    public void sendLeaguePointsUpdate(String periodSlug, String clanTag) {
        publish(newMessage(RedisSyncMessageType.LEAGUE_POINTS_CHANGED).setPeriodSlug(periodSlug).setClanTag(clanTag));
    }

    @Override
    public void sendLeagueRewardRunUpdate(String periodSlug) {
        publish(newMessage(RedisSyncMessageType.LEAGUE_REWARD_RUN_CHANGED).setPeriodSlug(periodSlug));
    }

    @Override
    public void sendClanThreadSync(String clanTag) {
        DiscordSyncLogger.debug(plugin, "publish CLAN_THREAD_SYNC clan=" + clanTag);
        publish(newMessage(RedisSyncMessageType.CLAN_THREAD_SYNC).setClanTag(clanTag));
    }

    @Override
    public void sendClanThreadRename(String previousClanTag, String clanTag) {
        DiscordSyncLogger.debug(plugin, "publish CLAN_THREAD_SYNC clan=" + clanTag + " previous=" + previousClanTag);
        publish(newMessage(RedisSyncMessageType.CLAN_THREAD_SYNC)
                .setPreviousClanTag(previousClanTag)
                .setClanTag(clanTag));
    }

    @Override
    public void sendClanThreadArchive(String clanTag) {
        DiscordSyncLogger.debug(plugin, "publish CLAN_THREAD_ARCHIVE clan=" + clanTag);
        publish(newMessage(RedisSyncMessageType.CLAN_THREAD_ARCHIVE).setClanTag(clanTag));
    }

    @Override
    public void sendClanThreadChat(String clanTag, String playerUuid, String playerName, String message) {
        DiscordSyncLogger.debug(plugin, "publish CLAN_THREAD_CHAT clan=" + clanTag + " player=" + playerName);
        ClanThreadChatPayload payload = new ClanThreadChatPayload(
                ClanThreadChatPayload.Direction.MINECRAFT_TO_DISCORD,
                clanTag,
                playerUuid,
                playerName,
                message);
        publish(newMessage(RedisSyncMessageType.CLAN_THREAD_CHAT)
                .setClanTag(clanTag)
                .setPayload(gson.toJson(payload)));
    }

    @Override
    public String getStatus() {
        return status;
    }

    public void handleMessage(RedisSyncMessage message) {
        if (message.isSelfEvent(serverId)) {
            DiscordSyncLogger.debug(plugin, "ignored self-event from " + message.getSourceServerId());
            return;
        }
        primaryThreadExecutor.accept(() -> handleMessageOnPrimaryThread(message));
    }

    void handleMessageOnPrimaryThread(RedisSyncMessage message) {
        switch (message.getType()) {
            case CLAN_CHANGED:
                reloadClan(message.getClanTag());
                break;
            case CLAN_DELETED:
                deleteClanFromMemory(message.getClanTag());
                break;
            case CLANPLAYER_CHANGED:
                reloadClanPlayer(message.getPlayerUuid());
                break;
            case CLANPLAYER_DELETED:
                deleteClanPlayerFromMemory(message.getPlayerUuid());
                break;
            case LEAGUE_PERIOD_CHANGED:
            case LEAGUE_POINTS_CHANGED:
            case LEAGUE_REWARD_RUN_CHANGED:
                plugin.getLeagueManager().reload();
                break;
            case CHAT_MESSAGE:
                SCMessage chat = gson.fromJson(message.getPayload(), SCMessage.class);
                if (chat != null && chat.getSender().getClan() != null) {
                    plugin.getChatManager().processChat(chat);
                }
                break;
            case BROADCAST_MESSAGE:
                onlinePlayersSupplier.get().forEach(player -> player.sendMessage(message.getPayload()));
                break;
            case PRIVATE_MESSAGE:
                Player player = localPlayerLookup.apply(message.getPlayerName());
                if (player != null) {
                    player.sendMessage(message.getPayload());
                }
                break;
            case CLAN_THREAD_CHAT:
                handleClanThreadChat(message);
                break;
            default:
                break;
        }
    }

    private void handleClanThreadChat(RedisSyncMessage message) {
        ClanThreadChatPayload payload = gson.fromJson(message.getPayload(), ClanThreadChatPayload.class);
        if (payload == null) {
            DiscordSyncLogger.warn(plugin, "CLAN_THREAD_CHAT invalid payload");
            return;
        }
        if (payload.getDirection() != ClanThreadChatPayload.Direction.DISCORD_TO_MINECRAFT) {
            DiscordSyncLogger.warn(plugin, "CLAN_THREAD_CHAT wrong direction: " + payload.getDirection());
            return;
        }
        if (payload.getPlayerUuid() == null || payload.getClanTag() == null || payload.getMessage() == null) {
            DiscordSyncLogger.warn(plugin, "CLAN_THREAD_CHAT invalid payload (missing uuid, clan tag, or message)");
            return;
        }

        UUID uuid;
        try {
            uuid = UUID.fromString(payload.getPlayerUuid());
        } catch (IllegalArgumentException ignored) {
            DiscordSyncLogger.warn(plugin, "CLAN_THREAD_CHAT invalid player uuid: " + payload.getPlayerUuid());
            return;
        }

        ClanPlayer clanPlayer = plugin.getClanManager().getClanPlayer(uuid);
        if (clanPlayer == null || clanPlayer.getClan() == null) {
            clanPlayer = plugin.getStorageManager().retrieveOneClanPlayer(uuid);
        }
        if (clanPlayer == null || clanPlayer.getClan() == null) {
            DiscordSyncLogger.warn(plugin, "CLAN_THREAD_CHAT player not in clan: uuid=" + payload.getPlayerUuid());
            return;
        }
        if (!Helper.tagKey(payload.getClanTag()).equals(Helper.tagKey(clanPlayer.getTag()))) {
            DiscordSyncLogger.warn(plugin, "CLAN_THREAD_CHAT tag mismatch expected=" + clanPlayer.getTag()
                    + " got=" + payload.getClanTag());
            return;
        }

        DiscordSyncLogger.debug(plugin, "Discord->MC chat clan=" + payload.getClanTag()
                + " player=" + payload.getPlayerName() + " msg=" + payload.getMessage());
        plugin.getChatManager().processChat(SCMessage.Source.DISCORD, ClanPlayer.Channel.CLAN,
                clanPlayer, payload.getMessage());
    }

    private void reloadClan(String tag) {
        if (tag == null) {
            return;
        }
        Clan reloaded = plugin.getStorageManager().retrieveOneClan(tag);
        if (reloaded == null) {
            deleteClanFromMemory(tag);
            return;
        }
        Clan current = plugin.getClanManager().getClan(tag);
        if (current == null) {
            plugin.getClanManager().importClan(reloaded);
            reloaded.validateWarring();
            return;
        }
        try {
            ObjectUtils.updateFields(reloaded, current);
            plugin.getStorageManager().applyClanBankStateToClan(current);
        } catch (IllegalAccessException ex) {
            plugin.getLogger().log(Level.SEVERE, "Unable to update clan from Redis event: " + tag, ex);
        }
    }

    private void deleteClanFromMemory(String tag) {
        if (tag == null) {
            return;
        }
        plugin.getClanManager().removeClan(tag);
        for (ClanPlayer cp : plugin.getClanManager().getAllClanPlayers()) {
            if (tag.equals(cp.getTag())) {
                cp.setClan(null);
                cp.setJoinDate(0);
                cp.setRank(null);
                cp.setLeader(false);
            }
        }
    }

    private void reloadClanPlayer(String playerUuid) {
        if (playerUuid == null) {
            return;
        }
        UUID uuid = UUID.fromString(playerUuid);
        ClanPlayer reloaded = plugin.getStorageManager().retrieveOneClanPlayer(uuid);
        if (reloaded == null) {
            plugin.getClanManager().deleteClanPlayerFromMemory(uuid);
            return;
        }
        if (reloaded.getClan() != null) {
            reloaded.getClan().importMember(reloaded);
        }
        plugin.getClanManager().importClanPlayer(reloaded);
    }

    private void deleteClanPlayerFromMemory(String playerUuid) {
        if (playerUuid != null) {
            plugin.getClanManager().deleteClanPlayerFromMemory(UUID.fromString(playerUuid));
        }
    }

    private RedisSyncMessage newMessage(RedisSyncMessageType type) {
        return new RedisSyncMessage(type, serverId);
    }

    private void publish(RedisSyncMessage message) {
        if (!"ok".equals(status) || pool == null) {
            warnThreadPublishDropped(message);
            return;
        }
        runRedisOperation(() -> {
            try (Jedis jedis = pool.getResource()) {
                jedis.publish(channel, codec.encode(message));
                if (message.getType() == RedisSyncMessageType.CLAN_THREAD_CHAT
                        || message.getType() == RedisSyncMessageType.CLAN_THREAD_SYNC
                        || message.getType() == RedisSyncMessageType.CLAN_THREAD_ARCHIVE) {
                    DiscordSyncLogger.debug(plugin, "published " + message.getType() + " to channel " + channel);
                }
            }
        });
    }

    private void warnThreadPublishDropped(RedisSyncMessage message) {
        if (message.getType() != RedisSyncMessageType.CLAN_THREAD_CHAT
                && message.getType() != RedisSyncMessageType.CLAN_THREAD_SYNC) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastThreadPublishWarningAt < 60_000L) {
            return;
        }
        lastThreadPublishWarningAt = now;
        DiscordSyncLogger.warn(plugin, "Redis thread event dropped (" + message.getType() + ", clan="
                + message.getClanTag() + "): proxy status=" + status);
    }

    private void runRedisOperation(Runnable operation) {
        try {
            operation.run();
        } catch (Exception ex) {
            degrade("operation failed: " + ex.getMessage(), ex);
        }
    }

    private void degrade(String reason, Exception ex) {
        status = "degraded: " + reason;
        if (ex == null) {
            plugin.getLogger().warning("Redis sync degraded: " + reason);
        } else {
            plugin.getLogger().log(Level.WARNING, "Redis sync degraded: " + reason, ex);
        }
    }
}

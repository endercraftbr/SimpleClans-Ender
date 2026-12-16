package net.sacredlabyrinth.phaed.simpleclans.proxy;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.Helper;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.VoteResult;
import net.sacredlabyrinth.phaed.simpleclans.chat.SCMessage;
import net.sacredlabyrinth.phaed.simpleclans.managers.LeagueManager;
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
import net.sacredlabyrinth.phaed.simpleclans.proxy.redis.PlayerActionPayload;
import net.sacredlabyrinth.phaed.simpleclans.utils.DiscordSyncLogger;
import net.sacredlabyrinth.phaed.simpleclans.utils.VanishUtils;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import redis.clients.jedis.Jedis;
import redis.clients.jedis.JedisPool;
import redis.clients.jedis.params.SetParams;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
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
    private final Consumer<Runnable> asyncExecutor;
    private final BiConsumer<Runnable, Long> delayedAsyncExecutor;
    private final ConcurrentHashMap<String, CompletableFuture<NetworkActionStatus>> pendingPlayerActions =
            new ConcurrentHashMap<>();
    private final java.util.Set<String> claimedPromoteRequests = ConcurrentHashMap.newKeySet();
    private JedisPool pool;
    private RedisSubscriber subscriber;
    private RedisPresenceService presenceService;
    private BukkitTask presenceTask;
    private volatile List<NetworkPlayerRef> networkPlayers = Collections.emptyList();
    private volatile String status = "disabled";
    private volatile long lastThreadPublishWarningAt;

    public RedisManager(SimpleClans plugin) {
        this(plugin, Bukkit::getPlayerExact, task -> Bukkit.getScheduler().runTask(plugin, task),
                Bukkit::getOnlinePlayers, task -> Bukkit.getScheduler().runTaskAsynchronously(plugin, task),
                (task, delay) -> Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, task, delay));
    }

    RedisManager(SimpleClans plugin, Function<String, Player> localPlayerLookup,
                 Consumer<Runnable> primaryThreadExecutor,
                 Supplier<Collection<? extends Player>> onlinePlayersSupplier) {
        this(plugin, localPlayerLookup, primaryThreadExecutor, onlinePlayersSupplier, Runnable::run,
                (task, delay) -> { });
    }

    RedisManager(SimpleClans plugin, Function<String, Player> localPlayerLookup,
                 Consumer<Runnable> primaryThreadExecutor,
                 Supplier<Collection<? extends Player>> onlinePlayersSupplier,
                 Consumer<Runnable> asyncExecutor) {
        this(plugin, localPlayerLookup, primaryThreadExecutor, onlinePlayersSupplier, asyncExecutor,
                (task, delay) -> { });
    }

    RedisManager(SimpleClans plugin, Function<String, Player> localPlayerLookup,
                 Consumer<Runnable> primaryThreadExecutor,
                 Supplier<Collection<? extends Player>> onlinePlayersSupplier,
                 Consumer<Runnable> asyncExecutor,
                 BiConsumer<Runnable, Long> delayedAsyncExecutor) {
        this.plugin = plugin;
        SyncSettingsManager settings = plugin.getSyncSettingsManager();
        this.serverId = settings.getServerId().trim().isEmpty() ? "local" : settings.getServerId().trim();
        this.channel = settings.getRedisChannel();
        this.localPlayerLookup = localPlayerLookup;
        this.primaryThreadExecutor = primaryThreadExecutor;
        this.onlinePlayersSupplier = onlinePlayersSupplier;
        this.asyncExecutor = asyncExecutor;
        this.delayedAsyncExecutor = delayedAsyncExecutor;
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
                    plugin.getSyncSettingsManager().getGroupId(), serverId,
                    plugin.getSyncSettingsManager().getPresenceTtlSeconds());
            subscriber = new RedisSubscriber(this, codec);
            Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
                try (Jedis jedis = pool.getResource()) {
                    jedis.subscribe(subscriber, channel);
                } catch (Exception ex) {
                    degrade("subscriber stopped: " + ex.getMessage(), ex);
                }
            });
            long refreshTicks = Math.max(1, plugin.getSyncSettingsManager().getPresenceRefreshSeconds()) * 20L;
            status = "ok";
            presenceTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin,
                    () -> runRedisOperation(this::refreshNetworkSnapshot),
                    0L, refreshTicks);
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
            if (subscriber.isSubscribed()) {
                subscriber.unsubscribe();
            }
            subscriber = null;
        }
        if (pool != null) {
            pool.close();
            pool = null;
        }
        status = "disabled";
        networkPlayers = Collections.emptyList();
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
        return findOnlinePlayer(playerName).isPresent();
    }

    @Override
    public void refreshPresence(Player player) {
        if (!"ok".equals(status) || presenceService == null) {
            return;
        }
        if (VanishUtils.isVanished(null, player)) {
            removePresence(player);
            return;
        }
        upsertCached(new NetworkPlayerRef(player.getUniqueId(), player.getName(), serverId));
        runAsyncRedisOperation(() -> {
            presenceService.refresh(player);
            networkPlayers = Collections.unmodifiableList(new ArrayList<>(presenceService.snapshot()));
        });
    }

    @Override
    public void removePresence(Player player) {
        removeCached(player.getUniqueId());
        if (!"ok".equals(status) || presenceService == null) {
            return;
        }
        Runnable removeTask = () -> {
            presenceService.remove(player);
            networkPlayers = Collections.unmodifiableList(new ArrayList<>(presenceService.snapshot()));
        };
        int delaySeconds = plugin.getSyncSettingsManager().getPresenceRemoveDelaySeconds();
        if (delaySeconds > 0) {
            delayedAsyncExecutor.accept(removeTask, (long) delaySeconds * 20L);
        } else {
            runAsyncRedisOperation(removeTask);
        }
    }

    @Override
    public boolean isPresentInInstanceGroup(Player player) {
        if (!"ok".equals(status) || presenceService == null) {
            return false;
        }
        if (plugin.getSyncSettingsManager().getGroupId().isEmpty()) {
            return false;
        }
        UUID playerUuid = player.getUniqueId();
        String playerName = player.getName();
        for (NetworkPlayerRef existing : networkPlayers) {
            if (existing.getName().equalsIgnoreCase(playerName)
                    && existing.getUuid().equals(playerUuid)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public Collection<NetworkPlayerRef> getOnlinePlayers() {
        return networkPlayers;
    }

    @Override
    public Optional<NetworkPlayerRef> findOnlinePlayer(String playerName) {
        Player local = localPlayerLookup.apply(playerName);
        if (local != null && !VanishUtils.isVanished(null, local)) {
            return Optional.of(new NetworkPlayerRef(local.getUniqueId(), local.getName(), serverId));
        }
        for (NetworkPlayerRef player : networkPlayers) {
            if (player.getName().equalsIgnoreCase(playerName)) {
                return Optional.of(player);
            }
        }
        return Optional.empty();
    }

    @Override
    public CompletableFuture<NetworkActionStatus> checkPlayerPermission(NetworkPlayerRef player, String permission) {
        Player local = localPlayerLookup.apply(player.getName());
        if (local != null && local.getUniqueId().equals(player.getUuid())) {
            if (VanishUtils.isVanished(null, local)) {
                return CompletableFuture.completedFuture(NetworkActionStatus.OFFLINE);
            }
            boolean allowed = plugin.getPermissionsManager() == null
                    ? local.hasPermission(permission) : plugin.getPermissionsManager().has(local, permission);
            return CompletableFuture.completedFuture(allowed
                    ? NetworkActionStatus.ALLOWED : NetworkActionStatus.DENIED);
        }
        if (!"ok".equals(status) || pool == null) {
            return CompletableFuture.completedFuture(NetworkActionStatus.UNAVAILABLE);
        }
        String correlationId = UUID.randomUUID().toString();
        PlayerActionPayload payload = new PlayerActionPayload();
        payload.correlationId = correlationId;
        payload.groupId = plugin.getSyncSettingsManager().getGroupId();
        payload.sourceServerId = serverId;
        payload.targetServerId = player.getServerId();
        payload.targetUuid = player.getUuid().toString();
        payload.targetName = player.getName();
        payload.permission = permission;
        payload.expiresAt = System.currentTimeMillis() + 3000L;
        CompletableFuture<NetworkActionStatus> future = new CompletableFuture<>();
        pendingPlayerActions.put(correlationId, future);
        publish(newMessage(RedisSyncMessageType.PLAYER_ACTION_REQUEST)
                .setClanGroupId(payload.groupId).setPayload(gson.toJson(payload)));
        delayedAsyncExecutor.accept(() -> {
            CompletableFuture<NetworkActionStatus> pending = pendingPlayerActions.remove(correlationId);
            if (pending != null) {
                pending.complete(NetworkActionStatus.UNAVAILABLE);
            }
        }, 60L);
        return future;
    }

    @Override
    public CompletableFuture<Boolean> createNetworkInvite(NetworkClanInvite invite, int ttlSeconds) {
        return supplyRedis(() -> {
            try (Jedis jedis = pool.getResource()) {
                String result = jedis.set(inviteKey(invite.getTargetUuid()), "P|" + gson.toJson(invite),
                        SetParams.setParams().nx().ex(Math.max(1, ttlSeconds)));
                return "OK".equals(result);
            }
        }, false);
    }

    @Override
    public CompletableFuture<Boolean> activateNetworkInvite(NetworkClanInvite invite) {
        return supplyRedis(() -> {
            String script = "local value=redis.call('get',KEYS[1]);"
                    + "if value and string.sub(value,1,2)=='P|' then local ttl=redis.call('ttl',KEYS[1]);"
                    + "if ttl>0 then redis.call('setex',KEYS[1],ttl,ARGV[1]);return 1 end end;return 0";
            try (Jedis jedis = pool.getResource()) {
                Object activated = jedis.eval(script, Collections.singletonList(inviteKey(invite.getTargetUuid())),
                        Collections.singletonList("A|" + gson.toJson(invite)));
                if (!Long.valueOf(1L).equals(activated)) {
                    return false;
                }
                jedis.publish(channel, codec.encode(newMessage(RedisSyncMessageType.CLAN_REQUEST_CHANGED)
                        .setClanGroupId(plugin.getSyncSettingsManager().getGroupId())
                        .setPlayerUuid(invite.getTargetUuid().toString())
                        .setPayload(gson.toJson(invite))));
                return true;
            }
        }, false);
    }

    @Override
    public CompletableFuture<Optional<NetworkClanInvite>> findNetworkInvite(UUID targetUuid) {
        return supplyRedis(() -> {
            try (Jedis jedis = pool.getResource()) {
                return decodeInvite(jedis.get(inviteKey(targetUuid)));
            }
        }, Optional.empty());
    }

    @Override
    public CompletableFuture<Optional<NetworkClanInvite>> consumeNetworkInvite(UUID targetUuid) {
        return supplyRedis(() -> {
            String script = "local value=redis.call('get',KEYS[1]);"
                    + "if value and string.sub(value,1,2)=='A|' then redis.call('del',KEYS[1]);return value end;return nil";
            try (Jedis jedis = pool.getResource()) {
                Object value = jedis.eval(script, Collections.singletonList(inviteKey(targetUuid)), Collections.emptyList());
                Optional<NetworkClanInvite> invite = decodeInvite(value == null ? null : value.toString());
                if (invite.isPresent()) {
                    jedis.publish(channel, codec.encode(newMessage(RedisSyncMessageType.CLAN_REQUEST_CHANGED)
                            .setClanGroupId(plugin.getSyncSettingsManager().getGroupId())
                            .setPlayerUuid(targetUuid.toString())));
                }
                return invite;
            }
        }, Optional.empty());
    }

    @Override
    public CompletableFuture<Boolean> cancelNetworkInvite(UUID targetUuid) {
        return supplyRedis(() -> {
            try (Jedis jedis = pool.getResource()) {
                return jedis.del(inviteKey(targetUuid)) > 0;
            }
        }, false);
    }

    @Override
    public boolean supportsNetworkRequests() {
        return true;
    }

    @Override
    public CompletableFuture<Boolean> createPromoteRequest(NetworkPromoteRequest request, int ttlSeconds) {
        return supplyRedis(() -> {
            String script = "if redis.call('exists',KEYS[1])==1 then return 0 end;"
                    + "redis.call('hset',KEYS[1],'payload',ARGV[1]);"
                    + "redis.call('hset',KEYS[1],ARGV[2],'ACCEPT');redis.call('expire',KEYS[1],ARGV[3]);return 1";
            try (Jedis jedis = pool.getResource()) {
                Object created = jedis.eval(script, Collections.singletonList(promoteKey(request.getClanTag())),
                        java.util.Arrays.asList(gson.toJson(request), "vote:" + request.getRequesterUuid(),
                                String.valueOf(Math.max(1, ttlSeconds))));
                if (!Long.valueOf(1L).equals(created)) {
                    return false;
                }
                jedis.publish(channel, codec.encode(newMessage(RedisSyncMessageType.CLAN_REQUEST_CHANGED)
                        .setClanGroupId(plugin.getSyncSettingsManager().getGroupId())
                        .setClanTag(request.getClanTag()).setPayload(gson.toJson(request))));
                return true;
            }
        }, false);
    }

    @Override
    public CompletableFuture<Optional<NetworkPromoteRequest>> findPromoteRequest(String clanTag) {
        return supplyRedis(() -> {
            try (Jedis jedis = pool.getResource()) {
                return decodePromoteRequest(jedis.hget(promoteKey(clanTag), "payload"));
            }
        }, Optional.empty());
    }

    @Override
    public CompletableFuture<Optional<NetworkPromoteVoteResult>> votePromoteRequest(
            String clanTag, UUID voterUuid, VoteResult vote) {
        return supplyRedis(() -> {
            String key = promoteKey(clanTag);
            try (Jedis jedis = pool.getResource()) {
                Optional<NetworkPromoteRequest> found = decodePromoteRequest(jedis.hget(key, "payload"));
                if (!found.isPresent() || !found.get().getAcceptorUuids().contains(voterUuid)) {
                    return Optional.empty();
                }
                long inserted = jedis.hsetnx(key, "vote:" + voterUuid, vote.name());
                Map<String, VoteResult> votes = readPromoteVotes(jedis.hgetAll(key));
                boolean ready = votes.keySet().containsAll(toUuidStrings(found.get().getAcceptorUuids()));
                NetworkPromoteVoteResult result = new NetworkPromoteVoteResult(found.get(), votes,
                        inserted == 1L, ready);
                if (ready) {
                    jedis.publish(channel, codec.encode(newMessage(RedisSyncMessageType.CLAN_REQUEST_READY)
                            .setClanGroupId(plugin.getSyncSettingsManager().getGroupId())
                            .setClanTag(clanTag).setPayload(gson.toJson(result))));
                    if (serverId.equals(found.get().getOwnerServerId())) {
                        String claimed = jedis.set(promoteClaimKey(found.get()), serverId,
                                SetParams.setParams().nx().ex(promoteClaimTtl(found.get())));
                        if ("OK".equals(claimed)) {
                            primaryThreadExecutor.accept(() -> plugin.getRequestManager().processNetworkPromote(result));
                        }
                    }
                }
                return Optional.of(result);
            }
        }, Optional.empty());
    }

    @Override
    public CompletableFuture<Boolean> completePromoteRequest(NetworkPromoteRequest request) {
        return supplyRedis(() -> {
            try (Jedis jedis = pool.getResource()) {
                return jedis.del(promoteKey(request.getClanTag())) > 0;
            }
        }, false);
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
    public void sendLeaguePeriodUpdate(String periodSlug) {
        publish(newMessage(RedisSyncMessageType.LEAGUE_PERIOD_CHANGED).setPeriodSlug(periodSlug));
    }

    @Override
    public void sendLeaguePointsUpdate(String periodSlug, String groupId, long clanId) {
        publish(newMessage(RedisSyncMessageType.LEAGUE_POINTS_CHANGED)
                .setPeriodSlug(periodSlug)
                .setClanGroupId(groupId)
                .setClanId(clanId));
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
        if (message == null || message.getType() == null) {
            return;
        }
        if (plugin.isLeagueOnly()) {
            if (message.getType() == RedisSyncMessageType.LEAGUE_PERIOD_CHANGED
                    || message.getType() == RedisSyncMessageType.LEAGUE_POINTS_CHANGED) {
                LeagueManager leagueManager = plugin.getLeagueManager();
                if (leagueManager != null) {
                    leagueManager.reload();
                }
            }
            return;
        }
        switch (message.getType()) {
            case LEAGUE_PERIOD_CHANGED:
            case LEAGUE_POINTS_CHANGED:
                LeagueManager leagueManager = plugin.getLeagueManager();
                if (leagueManager != null) {
                    leagueManager.reload();
                }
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
            case PLAYER_ACTION_REQUEST:
                handlePlayerActionRequest(message);
                break;
            case PLAYER_ACTION_RESULT:
                handlePlayerActionResult(message);
                break;
            case CLAN_REQUEST_CHANGED:
                handleClanRequestChanged(message);
                break;
            case CLAN_REQUEST_READY:
                handleClanRequestReady(message);
                break;
            default:
                break;
        }
    }

    private void handlePlayerActionRequest(RedisSyncMessage message) {
        PlayerActionPayload payload = gson.fromJson(message.getPayload(), PlayerActionPayload.class);
        if (!isLocalGroup(message.getClanGroupId()) || !isLocalGroup(payload == null ? null : payload.groupId)
                || payload.expiresAt < System.currentTimeMillis()
                || !serverId.equals(payload.targetServerId)) {
            return;
        }
        NetworkActionStatus result = NetworkActionStatus.OFFLINE;
        Player player = localPlayerLookup.apply(payload.targetName);
        if (player != null && player.getUniqueId().toString().equals(payload.targetUuid)
                && !VanishUtils.isVanished(null, player)) {
            boolean allowed = plugin.getPermissionsManager() == null
                    ? player.hasPermission(payload.permission)
                    : plugin.getPermissionsManager().has(player, payload.permission);
            result = allowed
                    ? NetworkActionStatus.ALLOWED : NetworkActionStatus.DENIED;
        }
        payload.status = result;
        payload.targetServerId = payload.sourceServerId;
        payload.sourceServerId = serverId;
        publish(newMessage(RedisSyncMessageType.PLAYER_ACTION_RESULT)
                .setClanGroupId(payload.groupId).setPayload(gson.toJson(payload)));
    }

    private void handlePlayerActionResult(RedisSyncMessage message) {
        PlayerActionPayload payload = gson.fromJson(message.getPayload(), PlayerActionPayload.class);
        if (!isLocalGroup(message.getClanGroupId()) || !isLocalGroup(payload == null ? null : payload.groupId)
                || payload.expiresAt < System.currentTimeMillis()
                || !serverId.equals(payload.targetServerId)) {
            return;
        }
        CompletableFuture<NetworkActionStatus> future = pendingPlayerActions.remove(payload.correlationId);
        if (future != null) {
            future.complete(payload.status == null ? NetworkActionStatus.UNAVAILABLE : payload.status);
        }
    }

    private void handleClanRequestChanged(RedisSyncMessage message) {
        if (!isLocalGroup(message.getClanGroupId()) || message.getPayload() == null
                || plugin.getRequestManager() == null) {
            return;
        }
        if (message.getClanTag() != null) {
            NetworkPromoteRequest request = gson.fromJson(message.getPayload(), NetworkPromoteRequest.class);
            if (request != null && request.getExpiresAt() >= System.currentTimeMillis()) {
                plugin.getRequestManager().notifyNetworkPromoteRequest(request);
            }
            return;
        }
        NetworkClanInvite invite = gson.fromJson(message.getPayload(), NetworkClanInvite.class);
        if (invite != null && invite.getExpiresAt() >= System.currentTimeMillis()) {
            plugin.getRequestManager().notifyNetworkInvite(invite);
        }
    }

    private void handleClanRequestReady(RedisSyncMessage message) {
        if (!isLocalGroup(message.getClanGroupId()) || message.getPayload() == null
                || plugin.getRequestManager() == null) {
            return;
        }
        NetworkPromoteVoteResult result = gson.fromJson(message.getPayload(), NetworkPromoteVoteResult.class);
        if (result == null || result.getRequest() == null
                || !serverId.equals(result.getRequest().getOwnerServerId())
                || result.getRequest().getExpiresAt() < System.currentTimeMillis()) {
            return;
        }
        String requestId = result.getRequest().getRequestId().toString();
        if (!claimedPromoteRequests.add(requestId)) {
            return;
        }
        supplyRedis(() -> {
            try (Jedis jedis = pool.getResource()) {
                String claimed = jedis.set(promoteClaimKey(result.getRequest()), serverId,
                        SetParams.setParams().nx().ex(promoteClaimTtl(result.getRequest())));
                return "OK".equals(claimed);
            }
        }, false).thenAccept(claimed -> {
            if (claimed) {
                primaryThreadExecutor.accept(() -> {
                    try {
                        plugin.getRequestManager().processNetworkPromote(result);
                    } finally {
                        claimedPromoteRequests.remove(requestId);
                    }
                });
            } else {
                claimedPromoteRequests.remove(requestId);
            }
        });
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

    private RedisSyncMessage newMessage(RedisSyncMessageType type) {
        return new RedisSyncMessage(type, serverId);
    }

    private boolean isLocalGroup(String groupId) {
        return groupId != null && groupId.equals(plugin.getSyncSettingsManager().getGroupId());
    }

    private void publish(RedisSyncMessage message) {
        if (!"ok".equals(status) || pool == null) {
            warnThreadPublishDropped(message);
            return;
        }
        runAsyncRedisOperation(() -> {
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

    private void runAsyncRedisOperation(Runnable operation) {
        asyncExecutor.accept(() -> runRedisOperation(operation));
    }

    private <T> CompletableFuture<T> supplyRedis(Supplier<T> operation, T unavailableValue) {
        if (!"ok".equals(status) || pool == null) {
            return CompletableFuture.completedFuture(unavailableValue);
        }
        CompletableFuture<T> future = new CompletableFuture<>();
        asyncExecutor.accept(() -> {
            try {
                future.complete(operation.get());
            } catch (Exception ex) {
                degrade("operation failed: " + ex.getMessage(), ex);
                future.complete(unavailableValue);
            }
        });
        return future;
    }

    private String inviteKey(UUID targetUuid) {
        return plugin.getSyncSettingsManager().getPresencePrefix() + ":v2:"
                + plugin.getSyncSettingsManager().getGroupId() + ":invite:" + targetUuid;
    }

    private Optional<NetworkClanInvite> decodeInvite(String payload) {
        if (payload == null || !payload.startsWith("A|")) {
            return Optional.empty();
        }
        NetworkClanInvite invite = gson.fromJson(payload.substring(2), NetworkClanInvite.class);
        if (invite == null || invite.getExpiresAt() < System.currentTimeMillis()) {
            return Optional.empty();
        }
        return Optional.of(invite);
    }

    private String promoteKey(String clanTag) {
        return plugin.getSyncSettingsManager().getPresencePrefix() + ":v2:"
                + plugin.getSyncSettingsManager().getGroupId() + ":promote:"
                + clanTag.toLowerCase(java.util.Locale.ROOT);
    }

    private Optional<NetworkPromoteRequest> decodePromoteRequest(String payload) {
        if (payload == null) {
            return Optional.empty();
        }
        NetworkPromoteRequest request = gson.fromJson(payload, NetworkPromoteRequest.class);
        if (request == null || request.getExpiresAt() < System.currentTimeMillis()) {
            return Optional.empty();
        }
        return Optional.of(request);
    }

    private Map<String, VoteResult> readPromoteVotes(Map<String, String> values) {
        Map<String, VoteResult> votes = new java.util.HashMap<>();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            if (!entry.getKey().startsWith("vote:")) {
                continue;
            }
            try {
                votes.put(entry.getKey().substring(5), VoteResult.valueOf(entry.getValue()));
            } catch (IllegalArgumentException ignored) {
                // Ignore unknown vote values from newer protocol versions.
            }
        }
        return votes;
    }

    private java.util.Set<String> toUuidStrings(Collection<UUID> uuids) {
        java.util.Set<String> result = new java.util.HashSet<>();
        for (UUID uuid : uuids) {
            result.add(uuid.toString());
        }
        return result;
    }

    private String promoteClaimKey(NetworkPromoteRequest request) {
        return promoteKey(request.getClanTag()) + ":claim:" + request.getRequestId();
    }

    private int promoteClaimTtl(NetworkPromoteRequest request) {
        long remainingSeconds = Math.max(1L, (request.getExpiresAt() - System.currentTimeMillis()) / 1000L);
        return (int) Math.min(Integer.MAX_VALUE, remainingSeconds + 60L);
    }

    private void refreshNetworkSnapshot() {
        List<Player> visiblePlayers = new ArrayList<>();
        for (Player player : onlinePlayersSupplier.get()) {
            if (VanishUtils.isVanished(null, player)) {
                presenceService.remove(player);
            } else {
                visiblePlayers.add(player);
            }
        }
        presenceService.refreshAll(visiblePlayers);
        networkPlayers = Collections.unmodifiableList(new ArrayList<>(presenceService.snapshot()));
    }

    private synchronized void upsertCached(NetworkPlayerRef ref) {
        List<NetworkPlayerRef> updated = new ArrayList<>(networkPlayers.size() + 1);
        for (NetworkPlayerRef player : networkPlayers) {
            if (!player.getUuid().equals(ref.getUuid())) {
                updated.add(player);
            }
        }
        updated.add(ref);
        networkPlayers = Collections.unmodifiableList(updated);
    }

    private synchronized void removeCached(UUID uuid) {
        List<NetworkPlayerRef> updated = new ArrayList<>(networkPlayers.size());
        for (NetworkPlayerRef player : networkPlayers) {
            if (!player.getUuid().equals(uuid)) {
                updated.add(player);
            }
        }
        networkPlayers = Collections.unmodifiableList(updated);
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

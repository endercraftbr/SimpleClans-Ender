package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.StorageManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SyncSettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.proxy.SyncMethod;
import net.sacredlabyrinth.phaed.simpleclans.state.BukkitClanStateProjection;
import net.sacredlabyrinth.phaed.simpleclans.state.JdbcClanStateRepository;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;
import org.bukkit.Bukkit;
import redis.clients.jedis.JedisPool;

import java.net.URI;
import java.sql.SQLException;
import java.time.Duration;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.logging.Level;

public final class ClanStateRuntimeFactory {

    private ClanStateRuntimeFactory() {
    }

    public static ClanStateRuntime create(SimpleClans plugin) {
        SyncSettingsManager sync = plugin.getSyncSettingsManager();
        String groupId = sync.getGroupId();
        if (groupId.isEmpty()) {
            groupId = sync.getEconomyGroupId();
        }
        String serverId = sync.getServerId();
        String buildFingerprint = plugin.getDescription().getVersion();
        boolean distributed = sync.getMethod() == SyncMethod.REDIS && !sync.getRedisUri().trim().isEmpty();
        StorageManager storage = plugin.getStorageManager();
        JdbcClanStateRepository repository = new JdbcClanStateRepository(
                () -> {
                    try {
                        return storage.getConnection();
                    } catch (RuntimeException ex) {
                        throw ex;
                    }
                },
                sync.getMainMysqlTablePrefix(),
                groupId,
                sync.isMainMysqlEnabled());
        BukkitClanStateProjection projection = new BukkitClanStateProjection(plugin.getClanManager());
        Executor mainThread = task -> {
            if (Bukkit.isPrimaryThread()) {
                task.run();
            } else if (MainThreadReentrancy.hasActivePump()) {
                MainThreadReentrancy.enqueue(task);
            } else {
                Bukkit.getScheduler().runTask(plugin, task);
            }
        };
        Executor jdbcExecutor = Executors.newFixedThreadPool(2, r -> {
            Thread thread = new Thread(r, "clan-state-jdbc");
            thread.setDaemon(true);
            return thread;
        });
        Duration leaseTtl = Duration.ofSeconds(Math.max(sync.getPresenceTtlSeconds(), 30));
        ClanStateTransport transport = createTransport(sync, groupId, serverId, buildFingerprint, leaseTtl);
        return new ClanStateRuntime(
                groupId,
                serverId,
                buildFingerprint,
                StateEvent.SCHEMA_VERSION,
                distributed,
                repository,
                transport,
                projection,
                mainThread,
                jdbcExecutor,
                leaseTtl);
    }

    private static ClanStateTransport createTransport(
            SyncSettingsManager sync,
            String groupId,
            String serverId,
            String buildFingerprint,
            Duration leaseTtl) {
        if (sync.getMethod() == SyncMethod.REDIS && !sync.getRedisUri().trim().isEmpty()) {
            try {
                JedisPool pool = new JedisPool(URI.create(sync.getRedisUri().trim()));
                return new RedisStreamClanStateTransport(
                        pool,
                        groupId,
                        serverId,
                        buildFingerprint,
                        StateEvent.SCHEMA_VERSION,
                        leaseTtl,
                        Duration.ofMillis(250));
            } catch (Exception ex) {
                SimpleClans.getInstance().getLogger().log(Level.SEVERE, "Redis state transport unavailable", ex);
            }
        }
        return new LocalClanStateTransport();
    }
}

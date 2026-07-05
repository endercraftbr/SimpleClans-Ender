package net.sacredlabyrinth.phaed.simpleclans.managers;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.proxy.SyncMethod;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.MYSQL_ENABLE;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.DISCORDCHAT_ENABLE;

public final class SyncSettingsManager {

    private final SimpleClans plugin;
    private final File syncFile;
    private final FileConfiguration config;

    public SyncSettingsManager(SimpleClans plugin) {
        this.plugin = plugin;
        this.syncFile = new File(plugin.getDataFolder(), "sync.yml");
        this.config = new YamlConfiguration();
        saveDefault();
        reload();
    }

    SyncSettingsManager(File syncFile) {
        this.plugin = null;
        this.syncFile = syncFile;
        this.config = new YamlConfiguration();
        reload();
    }

    public void reload() {
        try {
            if (syncFile.exists()) {
                config.load(syncFile);
            }
            loadDefaults();
            save();
        } catch (IOException | InvalidConfigurationException ex) {
            if (plugin != null) {
                plugin.getLogger().log(Level.SEVERE, "Unable to load sync.yml", ex);
            }
        }
    }

    public SyncMethod getMethod() {
        return SyncMethod.fromConfig(config.getString("sync.method"));
    }

    public boolean isRequireMysql() {
        return config.getBoolean("sync.require-mysql", true);
    }

    public String getRedisUri() {
        return config.getString("sync.redis.uri", "");
    }

    public String getRedisChannel() {
        return config.getString("sync.redis.channel", "simpleclans:sync");
    }

    public String getPresencePrefix() {
        return config.getString("sync.redis.presence-prefix", "simpleclans:presence");
    }

    public int getReconnectSeconds() {
        return config.getInt("sync.redis.reconnect-seconds", 10);
    }

    public int getPresenceRefreshSeconds() {
        return config.getInt("sync.redis.presence-refresh-seconds", 15);
    }

    public int getPresenceTtlSeconds() {
        return config.getInt("sync.redis.presence-ttl-seconds", 45);
    }

    public String getServerId() {
        return config.getString("instance.server-id", "survival");
    }

    public boolean isRewardMaster() {
        return config.getBoolean("league.reward-master", true);
    }

    public String getEconomyGroupId() {
        String groupId = config.getString("economy.group-id", "");
        if (groupId == null || groupId.trim().isEmpty()) {
            return getServerId();
        }
        return groupId.trim();
    }

    public boolean isEconomyMaster() {
        return config.getBoolean("economy.master", false);
    }

    public boolean isMultiInstanceRequested() {
        return getMethod() != SyncMethod.NONE;
    }

    public List<String> validate(SettingsManager settings) {
        boolean mysqlEnabled = settings != null && settings.is(MYSQL_ENABLE);
        List<String> warnings = validate(mysqlEnabled);
        if (getMethod() == SyncMethod.REDIS && settings != null && !settings.is(DISCORDCHAT_ENABLE)) {
            warnings.add("sync.method=redis but discordchat.enable=false; clan thread chat bridge is disabled");
        }
        return warnings;
    }

    List<String> validate(boolean mysqlEnabled) {
        List<String> warnings = new ArrayList<>();
        String rawMethod = config.getString("sync.method");
        SyncMethod method = getMethod();

        if (rawMethod != null && method == SyncMethod.NONE && !"none".equals(rawMethod.trim().toLowerCase(Locale.ROOT))) {
            warnings.add("sync.method is unknown; using none");
        }
        if (method == SyncMethod.REDIS && getRedisUri().trim().isEmpty()) {
            warnings.add("sync.method=redis requires sync.redis.uri");
        }
        if (isRequireMysql() && method != SyncMethod.NONE && !mysqlEnabled) {
            warnings.add("sync.require-mysql=true requires mysql.enable=true for multi-instance sync");
        }
        if (method != SyncMethod.NONE && getServerId().trim().isEmpty()) {
            warnings.add("instance.server-id is required for multi-instance sync");
        }
        if (isEconomyMaster() && method != SyncMethod.NONE && !mysqlEnabled) {
            warnings.add("economy.master=true requires mysql.enable=true for multi-instance economy");
        }

        return warnings;
    }

    FileConfiguration getConfig() {
        return config;
    }

    private void saveDefault() {
        if (plugin != null && !syncFile.exists()) {
            plugin.saveResource("sync.yml", false);
        }
    }

    private void loadDefaults() {
        if (plugin == null) {
            return;
        }
        InputStream defaults = plugin.getResource("sync.yml");
        if (defaults == null) {
            return;
        }
        config.setDefaults(YamlConfiguration.loadConfiguration(
                new InputStreamReader(defaults, StandardCharsets.UTF_8)));
        config.options().copyDefaults(true);
    }

    private void save() {
        try {
            config.save(syncFile);
        } catch (IOException ex) {
            if (plugin != null) {
                plugin.getLogger().log(Level.SEVERE, "Unable to save sync.yml", ex);
            }
        }
    }
}

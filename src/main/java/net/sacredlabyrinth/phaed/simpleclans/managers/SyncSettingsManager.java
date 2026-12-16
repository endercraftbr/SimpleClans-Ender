package net.sacredlabyrinth.phaed.simpleclans.managers;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.activeclan.RemoteClanSourceConfig;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueRole;
import net.sacredlabyrinth.phaed.simpleclans.proxy.SyncMethod;
import net.sacredlabyrinth.phaed.simpleclans.runtime.ClanRuntime;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Level;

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

    public int getPresenceRemoveDelaySeconds() {
        return config.getInt("sync.redis.presence-remove-delay-seconds", 5);
    }

    public String getServerId() {
        return config.getString("instance.server-id", "survival");
    }

    /**
     * @return the configured operating mode of this instance
     * @throws IllegalArgumentException if {@code instance.runtime} is set to an unrecognized value
     */
    public ClanRuntime getRuntime() {
        return ClanRuntime.fromConfig(config.getString("instance.runtime", ClanRuntime.FULL.getConfigValue()));
    }

    public boolean isMainMysqlEnabled() {
        return config.getBoolean("mysql.enable", false);
    }

    public String getMainMysqlHost() {
        return config.getString("mysql.host", "localhost");
    }

    public int getMainMysqlPort() {
        return config.getInt("mysql.port", 3306);
    }

    public String getMainMysqlDatabase() {
        return config.getString("mysql.database", "");
    }

    public String getMainMysqlUsername() {
        return config.getString("mysql.username", "");
    }

    public String getMainMysqlPassword() {
        return config.getString("mysql.password", "");
    }

    public String getMainMysqlTablePrefix() {
        return config.getString("mysql.table_prefix", "sc_");
    }

    public Set<String> getActiveClanSelectionWorlds() {
        Set<String> worlds = new LinkedHashSet<>();
        for (String world : config.getStringList("active-clan.selection-worlds")) {
            if (world != null && !world.trim().isEmpty()) {
                worlds.add(world.trim());
            }
        }
        return Collections.unmodifiableSet(worlds);
    }

    public Map<String, RemoteClanSourceConfig> getClanSources() {
        return RemoteClanSourceConfig.fromSection(config.getConfigurationSection("clan-sources"));
    }

    public LeagueRole getLeagueRole() {
        return LeagueRole.fromConfig(config.getString("league.role", "node"));
    }

    public String getGroupId() {
        String groupId = config.getString("instance.group-id", "");
        return groupId == null ? "" : groupId.trim();
    }

    public String getLeagueMysqlHost() {
        return config.getString("league.mysql.host", "");
    }

    public int getLeagueMysqlPort() {
        return config.getInt("league.mysql.port", 3306);
    }

    public String getLeagueMysqlDatabase() {
        return config.getString("league.mysql.database", "");
    }

    public String getLeagueMysqlUsername() {
        return config.getString("league.mysql.username", "");
    }

    public String getLeagueMysqlPassword() {
        return config.getString("league.mysql.password", "");
    }

    public String getLeagueTablePrefix() {
        return config.getString("league.mysql.table-prefix", "sc_");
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
        List<String> warnings = validate(isMainMysqlEnabled());
        if (getMethod() == SyncMethod.REDIS && settings != null && !settings.is(DISCORDCHAT_ENABLE)) {
            warnings.add("sync.method=redis but discordchat.enable=false; clan thread chat bridge is disabled");
        }
        return warnings;
    }

    List<String> validate(boolean mysqlEnabled) {
        List<String> warnings = new ArrayList<>();
        String rawMethod = config.getString("sync.method");
        SyncMethod method = getMethod();

        ClanRuntime runtime = null;
        try {
            runtime = getRuntime();
        } catch (IllegalArgumentException ex) {
            warnings.add(ex.getMessage());
        }

        if (rawMethod != null && method == SyncMethod.NONE && !"none".equals(rawMethod.trim().toLowerCase(Locale.ROOT))) {
            warnings.add("sync.method is unknown; using none");
        }
        if (method == SyncMethod.REDIS && getRedisUri().trim().isEmpty()) {
            warnings.add("sync.method=redis requires sync.redis.uri");
        }
        if (runtime == ClanRuntime.FULL && isRequireMysql() && method != SyncMethod.NONE && !mysqlEnabled) {
            warnings.add("sync.require-mysql=true requires mysql.enable=true for multi-instance sync");
        }
        if (runtime == ClanRuntime.FULL && method != SyncMethod.NONE && getGroupId().isEmpty()) {
            warnings.add("instance.group-id is required when instance.runtime=full and sync is enabled");
        }
        if (method != SyncMethod.NONE && getServerId().trim().isEmpty()) {
            warnings.add("instance.server-id is required for multi-instance sync");
        }
        if (isEconomyMaster() && method != SyncMethod.NONE && !mysqlEnabled) {
            warnings.add("economy.master=true requires mysql.enable=true for multi-instance economy");
        }

        warnings.addAll(validateLeagueSettings());

        if (runtime != null) {
            if (!runtime.supports(getLeagueRole())) {
                warnings.add("instance.runtime=" + runtime + " is incompatible with league.role=" + getLeagueRole()
                        + "; valid combinations are full+node, league-only+core, events+core");
            }
            if (runtime == ClanRuntime.EVENTS) {
                warnings.addAll(validateActiveClanSelection());
            }
        }

        return warnings;
    }

    List<String> validateActiveClanSelection() {
        List<String> warnings = new ArrayList<>();
        if (getActiveClanSelectionWorlds().isEmpty()) {
            warnings.add("active-clan.selection-worlds is required when instance.runtime=events");
        }

        ConfigurationSection sources = config.getConfigurationSection("clan-sources");
        if (sources == null || sources.getKeys(false).isEmpty()) {
            warnings.add("clan-sources is required when instance.runtime=events");
            return warnings;
        }

        for (String sourceId : sources.getKeys(false)) {
            if (sourceId == null || sourceId.trim().isEmpty()) {
                warnings.add("clan-sources contains an empty source id");
                continue;
            }
            String base = "clan-sources." + sourceId + ".mysql.";
            if (config.getString(base + "host", "").trim().isEmpty()) {
                warnings.add("clan-sources." + sourceId + ".mysql.host is required");
            }
            if (config.getString(base + "database", "").trim().isEmpty()) {
                warnings.add("clan-sources." + sourceId + ".mysql.database is required");
            }
            if (config.getString(base + "username", "").trim().isEmpty()) {
                warnings.add("clan-sources." + sourceId + ".mysql.username is required");
            }
            String tablePrefix = config.getString(base + "table-prefix", "");
            if (tablePrefix.trim().isEmpty() || !tablePrefix.matches("[A-Za-z0-9_]+")) {
                warnings.add("clan-sources." + sourceId + ".mysql.table-prefix must match [A-Za-z0-9_]+");
            }
        }

        return warnings;
    }

    List<String> validateLeagueSettings() {
        List<String> warnings = new ArrayList<>();
        LeagueRole role = getLeagueRole();
        String rawRole = config.getString("league.role", "node");
        if (rawRole != null && !"core".equalsIgnoreCase(rawRole) && !"node".equalsIgnoreCase(rawRole)) {
            warnings.add("league.role is invalid; using node");
        }
        if (getServerId().trim().isEmpty()) {
            warnings.add("instance.server-id is required for league configuration");
        }
        if (role == LeagueRole.NODE && getGroupId().isEmpty()) {
            warnings.add("instance.group-id is required when league.role=node");
        }
        if (getLeagueMysqlHost().trim().isEmpty()) {
            warnings.add("league.mysql.host is required");
        }
        if (getLeagueMysqlDatabase().trim().isEmpty()) {
            warnings.add("league.mysql.database is required");
        }
        if (getLeagueMysqlUsername().trim().isEmpty()) {
            warnings.add("league.mysql.username is required");
        }
        String prefix = getLeagueTablePrefix();
        if (prefix == null || prefix.trim().isEmpty() || !prefix.matches("[A-Za-z0-9_]+")) {
            warnings.add("league.mysql.table-prefix must match [A-Za-z0-9_]+");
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

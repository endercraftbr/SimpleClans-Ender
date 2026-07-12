package net.endercraft.clanleague.config;

import net.endercraft.clanleague.LeagueRole;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class LeagueSettings {

    private final LeagueRole role;
    private final String serverId;
    private final String groupId;
    private final String timeZone;
    private final String monthlyDisplayNameFormat;
    private final String mysqlHost;
    private final int mysqlPort;
    private final String mysqlDatabase;
    private final String mysqlUsername;
    private final String mysqlPassword;
    private final String tablePrefix;
    private final boolean redisEnabled;
    private final String redisHost;
    private final int redisPort;
    private final String redisPassword;
    private final int redisDatabase;
    private final String redisChannel;
    private final Map<String, String> groups;

    private LeagueSettings(LeagueRole role, String serverId, String groupId, String timeZone,
                           String monthlyDisplayNameFormat, String mysqlHost, int mysqlPort,
                           String mysqlDatabase, String mysqlUsername, String mysqlPassword,
                           String tablePrefix, boolean redisEnabled, String redisHost, int redisPort,
                           String redisPassword, int redisDatabase, String redisChannel,
                           Map<String, String> groups) {
        this.role = role;
        this.serverId = serverId;
        this.groupId = groupId;
        this.timeZone = timeZone;
        this.monthlyDisplayNameFormat = monthlyDisplayNameFormat;
        this.mysqlHost = mysqlHost;
        this.mysqlPort = mysqlPort;
        this.mysqlDatabase = mysqlDatabase;
        this.mysqlUsername = mysqlUsername;
        this.mysqlPassword = mysqlPassword;
        this.tablePrefix = tablePrefix;
        this.redisEnabled = redisEnabled;
        this.redisHost = redisHost;
        this.redisPort = redisPort;
        this.redisPassword = redisPassword;
        this.redisDatabase = redisDatabase;
        this.redisChannel = redisChannel;
        this.groups = groups;
    }

    public static LeagueSettings load(FileConfiguration config) {
        LeagueRole role = LeagueRole.fromConfig(config.getString("role", "node"));
        String serverId = trimToEmpty(config.getString("server-id", "server"));
        String groupId = trimToEmpty(config.getString("group-id", ""));
        if (role == LeagueRole.NODE && groupId.isEmpty()) {
            throw new IllegalStateException("group-id is required when role=node");
        }
        String timeZone = config.getString("time-zone", "America/Sao_Paulo");
        String monthlyDisplayNameFormat = config.getString("monthly-display-name-format",
                "Mensal {year}-{month}");

        String mysqlHost = trimToEmpty(config.getString("mysql.host", ""));
        if (mysqlHost.isEmpty()) {
            throw new IllegalStateException("mysql.host is required");
        }
        int mysqlPort = config.getInt("mysql.port", 3306);
        String mysqlDatabase = trimToEmpty(config.getString("mysql.database", ""));
        if (mysqlDatabase.isEmpty()) {
            throw new IllegalStateException("mysql.database is required");
        }
        String mysqlUsername = trimToEmpty(config.getString("mysql.username", ""));
        if (mysqlUsername.isEmpty()) {
            throw new IllegalStateException("mysql.username is required");
        }
        String mysqlPassword = config.getString("mysql.password", "");
        String tablePrefix = config.getString("mysql.table-prefix", "cl_");

        boolean redisEnabled = config.getBoolean("redis.enabled", true);
        String redisHost = config.getString("redis.host", "localhost");
        int redisPort = config.getInt("redis.port", 6379);
        String redisPassword = config.getString("redis.password", "");
        int redisDatabase = config.getInt("redis.database", 0);
        String redisChannel = config.getString("redis.channel", "clanleague:invalidate");

        Map<String, String> groups = loadGroups(config.getConfigurationSection("groups"));

        return new LeagueSettings(role, serverId, groupId, timeZone, monthlyDisplayNameFormat,
                mysqlHost, mysqlPort, mysqlDatabase, mysqlUsername, mysqlPassword, tablePrefix,
                redisEnabled, redisHost, redisPort, redisPassword, redisDatabase, redisChannel, groups);
    }

    private static Map<String, String> loadGroups(ConfigurationSection section) {
        if (section == null) {
            return Collections.emptyMap();
        }
        Map<String, String> groups = new LinkedHashMap<>();
        for (String groupId : section.getKeys(false)) {
            String displayName = section.getString(groupId + ".display-name", "");
            if (displayName == null) {
                displayName = "";
            }
            groups.put(groupId, displayName.trim());
        }
        return groups;
    }

    private static String trimToEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    public LeagueRole getRole() {
        return role;
    }

    public String getServerId() {
        return serverId;
    }

    public String getGroupId() {
        return groupId;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public String getMonthlyDisplayNameFormat() {
        return monthlyDisplayNameFormat;
    }

    public String getMysqlHost() {
        return mysqlHost;
    }

    public int getMysqlPort() {
        return mysqlPort;
    }

    public String getMysqlDatabase() {
        return mysqlDatabase;
    }

    public String getMysqlUsername() {
        return mysqlUsername;
    }

    public String getMysqlPassword() {
        return mysqlPassword;
    }

    public String getTablePrefix() {
        return tablePrefix;
    }

    public boolean isRedisEnabled() {
        return redisEnabled;
    }

    public String getRedisHost() {
        return redisHost;
    }

    public int getRedisPort() {
        return redisPort;
    }

    public String getRedisPassword() {
        return redisPassword;
    }

    public int getRedisDatabase() {
        return redisDatabase;
    }

    public String getRedisChannel() {
        return redisChannel;
    }

    public Map<String, String> getGroups() {
        return groups;
    }
}

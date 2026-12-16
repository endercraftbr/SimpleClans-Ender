package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

public final class RemoteClanSourceConfig {

    private static final Pattern TABLE_PREFIX_PATTERN = Pattern.compile("[A-Za-z0-9_]+");

    private final String groupId;
    private final String host;
    private final int port;
    private final String database;
    private final String username;
    private final String password;
    private final String tablePrefix;

    public RemoteClanSourceConfig(@NotNull String groupId, @NotNull String host, int port,
                                   @NotNull String database, @NotNull String username,
                                   @NotNull String password, @NotNull String tablePrefix) {
        if (groupId.trim().isEmpty()) {
            throw new IllegalArgumentException("groupId is required");
        }
        if (!TABLE_PREFIX_PATTERN.matcher(tablePrefix).matches()) {
            throw new IllegalArgumentException("Invalid table prefix: " + tablePrefix);
        }
        this.groupId = groupId.trim();
        this.host = host;
        this.port = port;
        this.database = database;
        this.username = username;
        this.password = password;
        this.tablePrefix = tablePrefix;
    }

    public String getGroupId() {
        return groupId;
    }

    public String getHost() {
        return host;
    }

    public int getPort() {
        return port;
    }

    public String getDatabase() {
        return database;
    }

    public String getUsername() {
        return username;
    }

    public String getPassword() {
        return password;
    }

    public String getTablePrefix() {
        return tablePrefix;
    }

    public String table(@NotNull String logicalName) {
        return tablePrefix + logicalName;
    }

    public static @NotNull Map<String, RemoteClanSourceConfig> fromSection(@Nullable ConfigurationSection section) {
        if (section == null) {
            return Collections.emptyMap();
        }
        Map<String, RemoteClanSourceConfig> sources = new LinkedHashMap<>();
        for (String groupId : section.getKeys(false)) {
            ConfigurationSection groupSection = section.getConfigurationSection(groupId);
            if (groupSection == null) {
                continue;
            }
            ConfigurationSection mysql = groupSection.getConfigurationSection("mysql");
            if (mysql == null) {
                throw new IllegalArgumentException("Missing mysql section for clan source: " + groupId);
            }
            String prefix = mysql.getString("table-prefix", "sc_");
            sources.put(groupId, new RemoteClanSourceConfig(
                    groupId,
                    mysql.getString("host", "localhost"),
                    mysql.getInt("port", 3306),
                    mysql.getString("database", ""),
                    mysql.getString("username", ""),
                    mysql.getString("password", ""),
                    prefix));
        }
        return Collections.unmodifiableMap(sources);
    }
}

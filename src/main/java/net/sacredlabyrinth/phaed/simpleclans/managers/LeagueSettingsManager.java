package net.sacredlabyrinth.phaed.simpleclans.managers;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.logging.Level;

public final class LeagueSettingsManager {

    private final SimpleClans plugin;
    private final File leagueFile;
    private final FileConfiguration config;

    public LeagueSettingsManager(SimpleClans plugin) {
        this.plugin = plugin;
        this.leagueFile = new File(plugin.getDataFolder(), "league.yml");
        this.config = new YamlConfiguration();
        saveDefault();
        reload();
    }

    LeagueSettingsManager(File leagueFile) {
        this.plugin = null;
        this.leagueFile = leagueFile;
        this.config = new YamlConfiguration();
        reload();
    }

    public void reload() {
        try {
            if (leagueFile.exists()) {
                config.load(leagueFile);
            }
            loadDefaults();
            save();
        } catch (Exception ex) {
            if (plugin != null) {
                plugin.getLogger().log(Level.SEVERE, "Unable to load league.yml", ex);
            }
        }
    }

    public boolean isEnabled() {
        return config.getBoolean("enabled", true);
    }

    public String getTimeZone() {
        return config.getString("time-zone", "America/Sao_Paulo");
    }

    public String getMonthlyDisplayNameFormat() {
        return config.getString("monthly.display-name-format", "Liga Mensal %month%/%year%");
    }

    public Map<String, String> getGroups() {
        ConfigurationSection section = config.getConfigurationSection("groups");
        if (section == null) {
            return Collections.emptyMap();
        }
        Map<String, String> groups = new LinkedHashMap<>();
        for (String groupId : section.getKeys(false)) {
            groups.put(groupId, config.getString("groups." + groupId + ".display-name", ""));
        }
        return groups;
    }

    FileConfiguration getConfig() {
        return config;
    }

    private void saveDefault() {
        if (plugin != null && !leagueFile.exists()) {
            plugin.saveResource("league.yml", false);
        }
    }

    private void loadDefaults() {
        if (plugin == null) {
            return;
        }
        InputStream defaults = plugin.getResource("league.yml");
        if (defaults == null) {
            return;
        }
        config.setDefaults(YamlConfiguration.loadConfiguration(
                new InputStreamReader(defaults, StandardCharsets.UTF_8)));
        config.options().copyDefaults(true);
    }

    private void save() throws IOException {
        config.save(leagueFile);
    }
}

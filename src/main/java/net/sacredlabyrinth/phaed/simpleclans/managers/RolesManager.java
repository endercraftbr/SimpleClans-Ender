package net.sacredlabyrinth.phaed.simpleclans.managers;

import net.sacredlabyrinth.phaed.simpleclans.RankPermission;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import org.bukkit.ChatColor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class RolesManager {

    private static final String ROLES_FILE = "roles.yml";
    private static final String DEFAULT_MATERIAL = "PAPER";
    private static final int DEFAULT_CATEGORY_ORDER = 999;

    private final @Nullable SimpleClans plugin;
    private final File rolesFile;
    private final Logger logger;

    private final Map<String, CategoryDefinition> categories = new HashMap<>();
    private final Map<String, PermissionDefinition> permissions = new HashMap<>();

    public RolesManager(@NotNull SimpleClans plugin) {
        this(plugin, new File(plugin.getDataFolder(), ROLES_FILE), plugin.getLogger());
    }

    RolesManager(@Nullable SimpleClans plugin, @NotNull File rolesFile, @NotNull Logger logger) {
        this.plugin = plugin;
        this.rolesFile = rolesFile;
        this.logger = logger;
    }

    public void load() {
        if (!rolesFile.exists()) {
            if (plugin != null) {
                plugin.saveResource(ROLES_FILE, false);
            } else {
                copyBundledRolesFile();
            }
            if (!rolesFile.exists()) {
                logger.severe("Unable to create " + ROLES_FILE + " in the plugin data folder");
                return;
            }
        }

        YamlConfiguration defaults = loadDefaults();
        YamlConfiguration loaded = new YamlConfiguration();
        loaded.setDefaults(defaults);
        try {
            loaded.load(rolesFile);
        } catch (IOException | InvalidConfigurationException ex) {
            logger.log(Level.SEVERE, "Failed to load " + ROLES_FILE + ": " + ex.getMessage(), ex);
        }

        mergeMissingKeys(loaded, defaults);
        parseConfiguration(loaded);
    }

    public void reload() {
        load();
    }

    @NotNull
    public String getDisplayName(@NotNull String permissionId) {
        PermissionDefinition definition = permissions.get(normalizeId(permissionId));
        if (definition != null && definition.displayName() != null && !definition.displayName().isEmpty()) {
            return ChatUtils.parseColors(definition.displayName());
        }
        return permissionId;
    }

    @NotNull
    public List<String> getDescriptionLines(@NotNull String permissionId) {
        PermissionDefinition definition = permissions.get(normalizeId(permissionId));
        if (definition == null || definition.description().isEmpty()) {
            return Collections.emptyList();
        }
        List<String> lines = new ArrayList<>(definition.description().size());
        for (String line : definition.description()) {
            lines.add(ChatUtils.parseColors(line));
        }
        return lines;
    }

    @NotNull
    public String getDescriptionSummary(@NotNull String permissionId) {
        List<String> lines = getDescriptionLines(permissionId);
        if (lines.isEmpty()) {
            return "";
        }
        return ChatColor.stripColor(lines.get(0));
    }

    @NotNull
    public String getCategoryId(@NotNull String permissionId) {
        PermissionDefinition definition = permissions.get(normalizeId(permissionId));
        if (definition != null && definition.categoryId() != null && !definition.categoryId().isEmpty()) {
            return definition.categoryId();
        }
        RankPermission rankPermission = RankPermission.fromId(permissionId);
        if (rankPermission != null) {
            return rankPermission.getDefaultCategory().getConfigId();
        }
        return "info";
    }

    @NotNull
    public String getCategoryDisplayName(@NotNull String permissionId) {
        return getCategoryDisplayNameById(getCategoryId(permissionId));
    }

    @NotNull
    public String getCategoryDisplayNameById(@NotNull String categoryId) {
        CategoryDefinition category = categories.get(normalizeId(categoryId));
        if (category != null && category.displayName() != null && !category.displayName().isEmpty()) {
            return ChatUtils.parseColors(category.displayName());
        }
        return categoryId;
    }

    public int getCategoryOrder(@NotNull String categoryId) {
        CategoryDefinition category = categories.get(normalizeId(categoryId));
        if (category != null) {
            return category.order();
        }
        return DEFAULT_CATEGORY_ORDER;
    }

    @NotNull
    public String getMaterialName(@NotNull String permissionId) {
        PermissionDefinition definition = permissions.get(normalizeId(permissionId));
        if (definition != null && definition.material() != null && !definition.material().isEmpty()) {
            return definition.material().toUpperCase(Locale.ROOT);
        }
        return DEFAULT_MATERIAL;
    }

    @NotNull
    public String formatPermissionLine(@NotNull String permissionId) {
        String displayName = getDisplayName(permissionId);
        String summary = getDescriptionSummary(permissionId);
        StringBuilder line = new StringBuilder(displayName);
        if (!summary.isEmpty()) {
            line.append(ChatColor.GRAY).append(" — ").append(ChatColor.GRAY).append(summary);
        }
        line.append(ChatColor.DARK_GRAY).append(" (").append(permissionId).append(")");
        return line.toString();
    }

    @NotNull
    public Comparator<RankPermission> permissionComparator() {
        return Comparator
                .comparingInt((RankPermission permission) -> getCategoryOrder(getCategoryId(permission.toString())))
                .thenComparing(permission -> ChatColor.stripColor(getDisplayName(permission.toString())),
                        String.CASE_INSENSITIVE_ORDER)
                .thenComparing(RankPermission::toString);
    }

    private void parseConfiguration(@NotNull YamlConfiguration config) {
        categories.clear();
        permissions.clear();

        ConfigurationSection categoriesSection = config.getConfigurationSection("categories");
        if (categoriesSection != null) {
            for (String key : categoriesSection.getKeys(false)) {
                ConfigurationSection section = categoriesSection.getConfigurationSection(key);
                if (section == null) {
                    continue;
                }
                categories.put(normalizeId(key), new CategoryDefinition(
                        key,
                        section.getString("display-name", key),
                        section.getInt("order", DEFAULT_CATEGORY_ORDER)
                ));
            }
        }

        ConfigurationSection permissionsSection = config.getConfigurationSection("permissions");
        parsePermissionsSection(permissionsSection, "");
    }

    private void parsePermissionsSection(@Nullable ConfigurationSection section, @NotNull String prefix) {
        if (section == null) {
            return;
        }
        for (String key : section.getKeys(false)) {
            String permissionId = prefix.isEmpty() ? key : prefix + "." + key;
            ConfigurationSection child = section.getConfigurationSection(key);
            if (child == null) {
                continue;
            }
            if (isPermissionDefinition(child)) {
                permissions.put(normalizeId(permissionId), new PermissionDefinition(
                        permissionId,
                        child.getString("display-name", permissionId),
                        child.getStringList("description"),
                        child.getString("category", ""),
                        child.getString("material", DEFAULT_MATERIAL)
                ));
            } else {
                parsePermissionsSection(child, permissionId);
            }
        }
    }

    private boolean isPermissionDefinition(@NotNull ConfigurationSection section) {
        return section.contains("display-name") || section.contains("description")
                || section.contains("category") || section.contains("material");
    }

    @NotNull
    private YamlConfiguration loadDefaults() {
        YamlConfiguration defaults = new YamlConfiguration();
        try (InputStream stream = openBundledDefaults()) {
            if (stream == null) {
                return defaults;
            }
            defaults.load(new InputStreamReader(stream, StandardCharsets.UTF_8));
        } catch (IOException | InvalidConfigurationException ex) {
            logger.log(Level.WARNING, "Failed to load bundled " + ROLES_FILE + " defaults", ex);
        }
        return defaults;
    }

    @Nullable
    private InputStream openBundledDefaults() {
        if (plugin != null) {
            InputStream stream = plugin.getResource(ROLES_FILE);
            if (stream != null) {
                return stream;
            }
        }
        return openClasspathResource(ROLES_FILE);
    }

    @Nullable
    private static InputStream openClasspathResource(@NotNull String resourcePath) {
        for (ClassLoader loader : new ClassLoader[]{
                RolesManager.class.getClassLoader(),
                Thread.currentThread().getContextClassLoader()
        }) {
            if (loader == null) {
                continue;
            }
            InputStream stream = loader.getResourceAsStream(resourcePath);
            if (stream != null) {
                return stream;
            }
        }
        return RolesManager.class.getResourceAsStream("/" + resourcePath);
    }

    private void copyBundledRolesFile() {
        try (InputStream stream = openBundledDefaults()) {
            if (stream == null) {
                return;
            }
            File parent = rolesFile.getParentFile();
            if (parent != null) {
                parent.mkdirs();
            }
            Files.copy(stream, rolesFile.toPath());
        } catch (IOException ex) {
            logger.log(Level.WARNING, "Failed to copy bundled " + ROLES_FILE, ex);
        }
    }

    private void mergeMissingKeys(@NotNull YamlConfiguration target, @NotNull YamlConfiguration defaults) {
        boolean changed = false;
        for (String key : defaults.getKeys(true)) {
            if (!target.contains(key)) {
                target.set(key, defaults.get(key));
                changed = true;
            }
        }
        if (changed) {
            try {
                target.save(rolesFile);
            } catch (IOException ex) {
                logger.log(Level.WARNING, "Failed to save merged " + ROLES_FILE, ex);
            }
        }
    }

    @NotNull
    private static String normalizeId(@NotNull String id) {
        return id.toLowerCase(Locale.ROOT);
    }

    private static final class CategoryDefinition {
        private final String id;
        private final String displayName;
        private final int order;

        private CategoryDefinition(@NotNull String id, @NotNull String displayName, int order) {
            this.id = id;
            this.displayName = displayName;
            this.order = order;
        }

        @NotNull
        private String displayName() {
            return displayName;
        }

        private int order() {
            return order;
        }
    }

    private static final class PermissionDefinition {
        private final String id;
        private final String displayName;
        private final List<String> description;
        private final String categoryId;
        private final String material;

        private PermissionDefinition(@NotNull String id, @NotNull String displayName, @NotNull List<String> description,
                                     @NotNull String categoryId, @NotNull String material) {
            this.id = id;
            this.displayName = displayName;
            this.description = description;
            this.categoryId = categoryId;
            this.material = material;
        }

        @NotNull
        private String displayName() {
            return displayName;
        }

        @NotNull
        private List<String> description() {
            return description;
        }

        @NotNull
        private String categoryId() {
            return categoryId;
        }

        @NotNull
        private String material() {
            return material;
        }
    }
}

package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class MenuYamlParser {

    private MenuYamlParser() {
    }

    @NotNull
    static MenuDefinition parse(@NotNull String id, @NotNull YamlConfiguration config) {
        String title = config.getString("title", id);
        int size = config.getInt("size", 27);
        boolean listControls = config.getBoolean("list-controls", false)
                || "default".equalsIgnoreCase(config.getString("list-controls", ""));

        Map<String, MenuItemDefinition> items = parseItems(config.getConfigurationSection("items"), false);
        Map<String, MenuItemDefinition> templates = parseItems(config.getConfigurationSection("templates"), true);
        Map<String, String> rewardLore = parseRewardLore(config.getConfigurationSection("reward-lore"));

        return new MenuDefinition(id, title, size, listControls, items, templates, rewardLore);
    }

    @NotNull
    private static Map<String, MenuItemDefinition> parseItems(@Nullable ConfigurationSection section, boolean template) {
        Map<String, MenuItemDefinition> items = new LinkedHashMap<>();
        if (section == null) {
            return items;
        }
        for (String key : section.getKeys(false)) {
            ConfigurationSection itemSection = section.getConfigurationSection(key);
            if (itemSection != null) {
                items.put(key, parseItem(itemSection, template));
            }
        }
        return items;
    }

    @NotNull
    private static MenuItemDefinition parseItem(@NotNull ConfigurationSection section, boolean template) {
        int slot = parseSlot(section.get("slot"));
        String material = section.getString("material", "STONE");
        int amount = section.getInt("amount", 1);
        int customModelData = section.getInt("custom-model-data", 0);
        boolean glow = section.getBoolean("glow", false);
        boolean hideAttributes = section.getBoolean("hide-attributes", true);
        String displayName = section.getString("display-name");
        List<String> lore = section.getStringList("lore");
        List<String> conditions = section.getStringList("conditions");
        String lorePermission = section.getString("lore-permission");
        String dynamicLore = section.getString("dynamic-lore");

        Map<String, MenuClickBinding> clickBindings = parseClickBindings(section);
        return new MenuItemDefinition(slot, material, amount, customModelData, glow, hideAttributes,
                displayName, lore, conditions, lorePermission, dynamicLore, clickBindings);
    }

    @NotNull
    private static Map<String, MenuClickBinding> parseClickBindings(@NotNull ConfigurationSection section) {
        Map<String, MenuClickBinding> bindings = new LinkedHashMap<>();
        ConfigurationSection clicksSection = section.getConfigurationSection("clicks");
        if (clicksSection != null) {
            for (String clickKey : clicksSection.getKeys(false)) {
                ConfigurationSection clickSection = clicksSection.getConfigurationSection(clickKey);
                if (clickSection != null) {
                    bindings.put(clickKey.toUpperCase(Locale.ROOT), parseClickBinding(clickKey, clickSection));
                }
            }
            return bindings;
        }

        String click = section.getString("click", "LEFT");
        List<String> actions = section.getStringList("actions");
        if (actions.isEmpty()) {
            return bindings;
        }
        bindings.put(click.toUpperCase(Locale.ROOT), new MenuClickBinding(
                parseClickType(click),
                section.getString("permission"),
                section.getString("rank-permission"),
                section.getBoolean("verified-only", false),
                section.getBoolean("confirmation", false),
                section.getBoolean("subcommand-update", false),
                actions
        ));
        return bindings;
    }

    @NotNull
    private static MenuClickBinding parseClickBinding(@NotNull String clickKey, @NotNull ConfigurationSection section) {
        return new MenuClickBinding(
                parseClickType(clickKey),
                section.getString("permission"),
                section.getString("rank-permission"),
                section.getBoolean("verified-only", false),
                section.getBoolean("confirmation", false),
                section.getBoolean("subcommand-update", false),
                section.getStringList("actions")
        );
    }

    @NotNull
    private static ClickType parseClickType(@NotNull String click) {
        try {
            return ClickType.valueOf(click.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            return ClickType.LEFT;
        }
    }

    private static int parseSlot(@Nullable Object raw) {
        if (raw == null) {
            return -1;
        }
        if (raw instanceof Number) {
            return ((Number) raw).intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(raw));
        } catch (NumberFormatException ex) {
            return -1;
        }
    }

    @NotNull
    private static Map<String, String> parseRewardLore(@Nullable ConfigurationSection section) {
        Map<String, String> rewardLore = new LinkedHashMap<>();
        if (section == null) {
            return rewardLore;
        }
        for (String key : section.getKeys(false)) {
            if (section.isString(key)) {
                rewardLore.put(key, section.getString(key, ""));
            }
        }
        return rewardLore;
    }

    @NotNull
    static Map<String, String> parseCommon(@NotNull YamlConfiguration config) {
        Map<String, String> common = new LinkedHashMap<>();
        for (String key : config.getKeys(false)) {
            if (config.isString(key)) {
                common.put(key, config.getString(key, ""));
            }
        }
        return common;
    }
}

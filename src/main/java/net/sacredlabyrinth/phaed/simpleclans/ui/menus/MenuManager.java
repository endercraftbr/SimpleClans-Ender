package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import net.sacredlabyrinth.phaed.simpleclans.utils.CurrencyFormat;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.ECONOMY_CREATION_PRICE;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.ECONOMY_PURCHASE_CLAN_CREATE;

public final class MenuManager {

    private final SimpleClans plugin;
    private final File menusFolder;
    private final Map<String, MenuDefinition> menus = new HashMap<>();
    private final Map<String, String> common = new HashMap<>();

    private MenuPlaceholderResolver placeholderResolver;
    private MenuConditionEvaluator conditionEvaluator;
    private MenuFrameRegistry frameRegistry;
    private MenuActionExecutor actionExecutor;
    private MenuDynamicLoreBuilder dynamicLoreBuilder;
    private MenuComponentFactory componentFactory;

    public MenuManager(@NotNull SimpleClans plugin) {
        this.plugin = plugin;
        this.menusFolder = new File(plugin.getDataFolder(), "menus");
        initServices();
    }

    MenuManager(@NotNull SimpleClans plugin, @NotNull File menusFolder) {
        this.plugin = plugin;
        this.menusFolder = menusFolder;
        initServices();
    }

    private void initServices() {
        this.placeholderResolver = new MenuPlaceholderResolver();
        this.conditionEvaluator = new MenuConditionEvaluator();
        this.frameRegistry = new MenuFrameRegistry();
        this.actionExecutor = new MenuActionExecutor(this, frameRegistry, placeholderResolver);
        this.dynamicLoreBuilder = new MenuDynamicLoreBuilder(this);
        this.componentFactory = new MenuComponentFactory(this, conditionEvaluator, placeholderResolver,
                actionExecutor, dynamicLoreBuilder);
    }

    public void load() {
        copyDefaults();
        reload();
    }

    public void reload() {
        copyDefaults();
        menus.clear();
        common.clear();
        loadCommon();
        if (!menusFolder.exists() && !menusFolder.mkdirs()) {
            plugin.getLogger().warning("Could not create menus folder");
            return;
        }
        File[] files = menusFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (file.getName().startsWith("_")) {
                continue;
            }
            String id = file.getName().substring(0, file.getName().length() - 4).toLowerCase(Locale.ROOT);
            try {
                YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
                menus.put(id, MenuYamlParser.parse(id, config));
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load menu " + file.getName(), ex);
            }
        }
        if (menus.isEmpty()) {
            plugin.getLogger().severe("No menus loaded from " + menusFolder.getPath()
                    + "; bundled menu resources may be missing from the plugin JAR");
        }
    }

    public void openMenu(@NotNull String menuId, @Nullable SCFrame parent, @NotNull Player viewer,
                         @NotNull MenuContext context) {
        InventoryDrawer.open(new YamlMenuFrame(parent, viewer, menuId.toLowerCase(Locale.ROOT), context));
    }

    public void openMain(@NotNull Player viewer) {
        MenuContext context = createViewerContext(viewer);
        openMenu(getMainMenuId(context), null, viewer, context);
    }

    @NotNull
    static String getMainMenuId(@NotNull MenuContext context) {
        return context.getClan() == null ? "no-clan" : "main";
    }

    @NotNull
    public MenuContext createViewerContext(@NotNull Player viewer) {
        MenuContext context = new MenuContext(viewer);
        if (plugin.getClanManager() != null) {
            context.setClan(plugin.getClanManager().getCreateClanPlayer(viewer.getUniqueId()).getClan());
        }
        if (context.getClan() == null) {
            double price = plugin.getSettingsManager().is(ECONOMY_PURCHASE_CLAN_CREATE)
                    ? plugin.getSettingsManager().getDouble(ECONOMY_CREATION_PRICE) : 0;
            context.putPlaceholder("price", price == 0 ? getCommon("none") : CurrencyFormat.format(price));
        }
        if (plugin.getClanLeagueHook() != null && plugin.getClanLeagueHook().isAvailable()) {
            try {
                MenuLeaguePlaceholderSupplier.populate(context, plugin.getClanLeagueHook(), context.getClan(),
                        getCommon("none"));
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.WARNING, "Failed to load league placeholders for menu", ex);
            }
        }
        return context;
    }

    @Nullable
    public MenuDefinition getMenu(@NotNull String id) {
        return menus.get(id.toLowerCase(Locale.ROOT));
    }

    @NotNull
    public MenuDefinition getRequiredMenu(@NotNull String id) {
        MenuDefinition menu = getMenu(id);
        if (menu == null) {
            throw new IllegalStateException("Menu not found: " + id);
        }
        return menu;
    }

    @NotNull
    public String resolveTitle(@NotNull String menuId, @NotNull Player viewer, @NotNull MenuContext context) {
        return placeholderResolver.resolve(getRequiredMenu(menuId).getTitle(), viewer, context);
    }

    @NotNull
    public String getCommon(@NotNull String key) {
        return ChatUtils.parseColors(common.getOrDefault(key, key));
    }

    @NotNull
    public String getCommon(@NotNull String key, @NotNull Player viewer, @NotNull MenuContext context) {
        return placeholderResolver.resolve(getCommon(key), viewer, context);
    }

    @NotNull
    public MenuComponentFactory getComponentFactory() {
        return componentFactory;
    }

    @NotNull
    public MenuPlaceholderResolver getPlaceholderResolver() {
        return placeholderResolver;
    }

    @NotNull
    public MenuActionExecutor getActionExecutor() {
        return actionExecutor;
    }

    @NotNull
    public MenuFrameRegistry getFrameRegistry() {
        return frameRegistry;
    }

    @NotNull
    public Map<String, MenuDefinition> getMenus() {
        return Collections.unmodifiableMap(menus);
    }

    @NotNull
    public File getMenusFolder() {
        return menusFolder;
    }

    private void loadCommon() {
        File commonFile = new File(menusFolder, "_common.yml");
        if (!commonFile.exists()) {
            copyResource("menus/_common.yml", commonFile);
        }
        if (!commonFile.exists()) {
            return;
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(commonFile);
        common.putAll(MenuYamlParser.parseCommon(config));
    }

    private void copyDefaults() {
        if (!menusFolder.exists() && !menusFolder.mkdirs()) {
            plugin.getLogger().warning("Could not create menus folder");
        }
        copyBundledMenusFromResources();
    }

    private void copyBundledMenusFromResources() {
        String[] knownMenus = {
                "_common.yml", "main.yml", "no-clan.yml", "staff.yml", "pending-invites.yml",
                "confirmation.yml", "warning.yml", "clan-details.yml", "clan-profile.yml", "player-details.yml",
                "clan-list.yml", "roster.yml", "profile-roster.yml", "invite.yml", "leaderboard.yml", "coords.yml",
                "allies.yml", "profile-allies.yml", "add-ally.yml", "rivals.yml", "profile-rivals.yml", "add-rival.yml", "ranks.yml",
                "permissions.yml", "add-permission.yml", "bank.yml", "bank-history.yml",
                "league-ranking.yml", "league-history.yml", "league-clan-details.yml",
                "language-selector.yml", "staff-clan-list.yml",
                "staff-clan-details.yml", "staff-player-list.yml", "staff-player-details.yml"
        };
        for (String menu : knownMenus) {
            copyResourceIfMissing("menus/" + menu, new File(menusFolder, menu));
        }
    }

    private void copyResourceIfMissing(@NotNull String resourcePath, @NotNull File target) {
        if (target.exists()) {
            return;
        }
        copyResource(resourcePath, target);
    }

    private void copyResource(@NotNull String resourcePath, @NotNull File target) {
        try (InputStream in = openBundledResource(resourcePath)) {
            if (in == null) {
                plugin.getLogger().warning("Menu resource not found in plugin JAR: " + resourcePath);
                return;
            }
            File parent = target.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            YamlConfiguration defaults = YamlConfiguration.loadConfiguration(new InputStreamReader(in, StandardCharsets.UTF_8));
            defaults.save(target);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.WARNING, "Could not copy menu resource " + resourcePath, ex);
        }
    }

    @Nullable
    private InputStream openBundledResource(@NotNull String resourcePath) {
        InputStream stream = plugin.getResource(resourcePath);
        if (stream != null) {
            return stream;
        }
        for (ClassLoader loader : new ClassLoader[]{
                MenuManager.class.getClassLoader(),
                Thread.currentThread().getContextClassLoader()
        }) {
            if (loader == null) {
                continue;
            }
            stream = loader.getResourceAsStream(resourcePath);
            if (stream != null) {
                return stream;
            }
        }
        return null;
    }
}

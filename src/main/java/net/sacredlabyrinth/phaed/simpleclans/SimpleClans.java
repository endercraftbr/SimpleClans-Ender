package net.sacredlabyrinth.phaed.simpleclans;

import co.aikar.commands.BukkitCommandIssuer;
import net.sacredlabyrinth.phaed.simpleclans.activeclan.ActiveClanMirrorRegistry;
import net.sacredlabyrinth.phaed.simpleclans.activeclan.ActiveClanSelectionFramePresenter;
import net.sacredlabyrinth.phaed.simpleclans.activeclan.ActiveClanSelectionStore;
import net.sacredlabyrinth.phaed.simpleclans.activeclan.BukkitMainThreadExecutor;
import net.sacredlabyrinth.phaed.simpleclans.activeclan.DefaultActiveClanService;
import net.sacredlabyrinth.phaed.simpleclans.activeclan.EventClanStateObserver;
import net.sacredlabyrinth.phaed.simpleclans.activeclan.RemoteClanDirectory;
import net.sacredlabyrinth.phaed.simpleclans.activeclan.api.ActiveClanService;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateService;
import net.sacredlabyrinth.phaed.simpleclans.sync.state.ClanStateRuntime;
import net.sacredlabyrinth.phaed.simpleclans.sync.state.ClanStateRuntimeFactory;
import net.sacredlabyrinth.phaed.simpleclans.sync.state.LocalClanStateTransport;
import net.sacredlabyrinth.phaed.simpleclans.sync.state.RedisStreamClanStateTransport;
import net.sacredlabyrinth.phaed.simpleclans.commands.SCCommandManager;
import net.sacredlabyrinth.phaed.simpleclans.hooks.papi.SimpleClansExpansion;
import net.sacredlabyrinth.phaed.simpleclans.language.LanguageResource;
import net.sacredlabyrinth.phaed.simpleclans.listeners.*;
import net.sacredlabyrinth.phaed.simpleclans.loggers.BankLogger;
import net.sacredlabyrinth.phaed.simpleclans.loggers.CSVBankLogger;
import net.sacredlabyrinth.phaed.simpleclans.loggers.CompositeBankLogger;
import net.sacredlabyrinth.phaed.simpleclans.loggers.DatabaseBankLogger;
import net.sacredlabyrinth.phaed.simpleclans.managers.*;
import net.sacredlabyrinth.phaed.simpleclans.managers.broadcast.GlobalBroadcastService;
import net.sacredlabyrinth.phaed.simpleclans.migrations.BbMigration;
import net.sacredlabyrinth.phaed.simpleclans.migrations.ChatFormatMigration;
import net.sacredlabyrinth.phaed.simpleclans.migrations.LanguageMigration;
import net.sacredlabyrinth.phaed.simpleclans.proxy.SyncMethod;
import net.sacredlabyrinth.phaed.simpleclans.proxy.BungeeManager;
import net.sacredlabyrinth.phaed.simpleclans.proxy.NoOpProxyManager;
import net.sacredlabyrinth.phaed.simpleclans.proxy.ProxyManager;
import net.sacredlabyrinth.phaed.simpleclans.proxy.RedisManager;
import net.sacredlabyrinth.phaed.simpleclans.proxy.SyncMethod;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueModule;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueRole;
import net.sacredlabyrinth.phaed.simpleclans.runtime.ClanRuntime;
import net.sacredlabyrinth.phaed.simpleclans.runtime.EventsRuntimeComposition;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueGroupRegistry;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsService;
import net.sacredlabyrinth.phaed.simpleclans.economy.ClanBankService;
import net.sacredlabyrinth.phaed.simpleclans.economy.EconomyTaskGate;
import net.sacredlabyrinth.phaed.simpleclans.tasks.*;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryController;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuManager;
import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import net.sacredlabyrinth.phaed.simpleclans.utils.TagValidator;
import net.sacredlabyrinth.phaed.simpleclans.utils.UpdateChecker;
import net.sacredlabyrinth.phaed.simpleclans.uuid.UUIDMigration;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;
import org.bstats.charts.SingleLineChart;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.text.MessageFormat;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import redis.clients.jedis.JedisPool;
import net.sacredlabyrinth.phaed.simpleclans.sync.state.ClanStateTransport;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.*;
import static org.bukkit.Bukkit.getPluginManager;

/**
 * @author Phaed
 */
public class SimpleClans extends JavaPlugin {

    private final ArrayList<String> messages = new ArrayList<>();

    private static SimpleClans instance;
    private static LanguageResource languageResource;
    private static final Logger logger = Logger.getLogger("SimpleClans");
    private SCCommandManager commandManager;
    private ClanManager clanManager;
    private RequestManager requestManager;
    private StorageManager storageManager;
    private SettingsManager settingsManager;
    private LeagueSettingsManager leagueSettingsManager;
    private PermissionsManager permissionsManager;
    private TeleportManager teleportManager;
    private ProtectionManager protectionManager;
    private ChatManager chatManager;
    private ProxyManager proxyManager;
    private SyncSettingsManager syncSettingsManager;
    private LeagueModule leagueModule;
    private MenuManager menuManager;
    private GlobalBroadcastService globalBroadcastService;
    private boolean hasUUID;
    private static final Pattern ACF_PLACEHOLDER_PATTERN = Pattern.compile("\\{(?<key>[a-zA-Z]+?)}");

    private BankLogger bankLogger;
    private ClanBankService clanBankService;
    private TagValidator tagValidator;
    private ClanRuntime runtime;
    private ActiveClanService activeClanService;
    private ActiveClanMirrorRegistry activeClanMirrorRegistry;
    private ActiveClanSelectionStore activeClanSelectionStore;
    private RemoteClanDirectory remoteClanDirectory;
    private ClanStateRuntime clanStateRuntime;
    private final Map<String, EventClanStateObserver> eventClanObservers = new LinkedHashMap<>();

    /**
     * @return the logger
     */
    @Deprecated
    public static Logger getLog() {
        return logger;
    }

    public static void debug(String msg) {
        //instance may be null during tests
        if (getInstance() == null || getInstance().getSettingsManager().is(DEBUG)) {
            logger.log(Level.INFO, msg);
        }
    }

    /**
     * @return the instance
     */
    public static SimpleClans getInstance() {
        return instance;
    }

    @Deprecated
    public static void log(String msg, Object... arg) {
        if (arg == null || arg.length == 0) {
            logger.log(Level.INFO, msg);
        } else {
            logger.log(Level.INFO, MessageFormat.format(msg, arg));
        }
    }

    @Override
    public void onEnable() {
        instance = this;
        new LanguageMigration(this).migrate();
        settingsManager = new SettingsManager(this);
        leagueSettingsManager = new LeagueSettingsManager(this);
        syncSettingsManager = new SyncSettingsManager(this);
        runtime = syncSettingsManager.getRuntime();

        LeagueRole role = syncSettingsManager.getLeagueRole();
        if (!runtime.supports(role)) {
            getLogger().severe("Invalid configuration: instance.runtime=" + runtime + " is incompatible with "
                    + "league.role=" + role.name().toLowerCase(Locale.ROOT) + "; valid combinations are "
                    + "full+node, league-only+core, events+core. Disabling SimpleClans.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        leagueModule = new LeagueModule(this);

        switch (EventsRuntimeComposition.resolveStartupPath(runtime)) {
            case LEAGUE_ONLY:
                startLeagueOnlyRuntime();
                return;
            case EVENTS:
                startEventsRuntime();
                return;
            case FULL:
            default:
                if (!leagueModule.start()) {
                    getLogger().severe("League module is unavailable; clan features remain active without league scoring");
                }
                startFullClanRuntime();
        }
    }

    private void startLeagueOnlyRuntime() {
        new BbMigration(settingsManager);
        new ChatFormatMigration(settingsManager);
        languageResource = new LanguageResource();
        this.hasUUID = UUIDMigration.canReturnUUID();
        permissionsManager = new PermissionsManager();
        proxyManager = createProxyManager();
        menuManager = new MenuManager(this);
        menuManager.load();
        proxyManager.start();
        if (!leagueModule.start()) {
            getLogger().severe("League core failed to start; league commands and menus may be unavailable");
        }
        registerLeagueEvents();
        commandManager = new SCCommandManager(this);
        logStatus();
        startLeagueLifecycleTask();
    }

    /**
     * Isolated events runtime: active-clan mirrors, local chat, league core, no StorageManager.
     * Subsystem failures stay unavailable with an actionable log and never fall through to FULL.
     */
    private void startEventsRuntime() {
        new BbMigration(settingsManager);
        new ChatFormatMigration(settingsManager);
        languageResource = new LanguageResource();
        this.hasUUID = UUIDMigration.canReturnUUID();

        permissionsManager = new PermissionsManager();
        clanManager = new ClanManager();
        activeClanMirrorRegistry = new ActiveClanMirrorRegistry(clanManager);
        proxyManager = createProxyManager();
        menuManager = new MenuManager(this);
        menuManager.load();
        proxyManager.start();
        chatManager = new ChatManager(this);

        if (!leagueModule.start()) {
            getLogger().severe("League core failed to start on events runtime; league commands and menus may be unavailable");
        }

        try {
            LeagueGroupRegistry groupRegistry = leagueModule.getGroupRegistry();
            if (groupRegistry == null) {
                throw new IllegalStateException("League group registry is unavailable; check league.groups and league MySQL");
            }
            remoteClanDirectory = new RemoteClanDirectory(groupRegistry, syncSettingsManager.getClanSources());
            activeClanSelectionStore = new ActiveClanSelectionStore(getDataFolder());
            ActiveClanSelectionFramePresenter presenter = new ActiveClanSelectionFramePresenter(groupRegistry);
            activeClanService = new DefaultActiveClanService(
                    remoteClanDirectory,
                    activeClanSelectionStore,
                    activeClanMirrorRegistry,
                    presenter,
                    new BukkitMainThreadExecutor(this),
                    syncSettingsManager.getActiveClanSelectionWorlds(),
                    eventClanObservers);
            getServer().getServicesManager().register(ActiveClanService.class, activeClanService, this, ServicePriority.Normal);
        } catch (Exception ex) {
            getLogger().log(Level.SEVERE, "Active clan subsystem failed to start; selection and materialization are unavailable. "
                    + "Fix clan-sources / active-clans.db / league.groups. Events runtime will NOT fall back to full.", ex);
            activeClanService = null;
            closeQuietly(activeClanSelectionStore);
            activeClanSelectionStore = null;
            closeQuietly(remoteClanDirectory);
            remoteClanDirectory = null;
        }

        startEventClanObservers();

        registerEventsRuntimeListeners();
        commandManager = new SCCommandManager(this);
        logStatus();
        startLeagueLifecycleTask();
    }

    private void startFullClanRuntime() {
        new BbMigration(settingsManager);
        new ChatFormatMigration(settingsManager);
        languageResource = new LanguageResource();
        this.hasUUID = UUIDMigration.canReturnUUID();

        permissionsManager = new PermissionsManager();
        requestManager = new RequestManager();
        clanManager = new ClanManager();
        globalBroadcastService = new GlobalBroadcastService(this);
        proxyManager = createProxyManager();
        storageManager = new StorageManager();
        try {
            clanStateRuntime = ClanStateRuntimeFactory.create(this);
            clanStateRuntime.start();
        } catch (Exception ex) {
            getLogger().log(Level.SEVERE, "Clan state runtime failed to start; clan commands and menus may be unavailable", ex);
            closeQuietly(clanStateRuntime);
            clanStateRuntime = null;
        }
        menuManager = new MenuManager(this);
        menuManager.load();
        proxyManager.start();
        teleportManager = new TeleportManager();
        protectionManager = new ProtectionManager();
        protectionManager.registerListeners();
        chatManager = new ChatManager(this);
        registerEvents();
        permissionsManager.loadPermissions();
        commandManager = new SCCommandManager(this);
        bankLogger = new CompositeBankLogger(new CSVBankLogger(this), new DatabaseBankLogger(this));
        clanBankService = new ClanBankService(this);
        clanBankService.recoverPendingOperations();

        tagValidator = new TagValidator(settingsManager, syncSettingsManager, permissionsManager);

        logStatus();
        startTasks();
        startMetrics();
        hookIntoPAPI();
        new UpdateChecker(this).check();
    }

    private void registerLeagueEvents() {
        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new InventoryController(), this);
    }

    private void registerEventsRuntimeListeners() {
        PluginManager pm = getServer().getPluginManager();
        if (activeClanService != null && activeClanMirrorRegistry != null) {
            pm.registerEvents(new ActiveClanPlayerListener(activeClanService, activeClanMirrorRegistry), this);
        }
        pm.registerEvents(new EventsChatListener(this), this);
        pm.registerEvents(new FriendlyFire(this), this);
        pm.registerEvents(new InventoryController(), this);
    }

    private void logStatus() {
        getLogger().info("Multithreading: " + settingsManager.is(PERFORMANCE_USE_THREADS));
        getLogger().info("BungeeCord: " + settingsManager.is(PERFORMANCE_USE_BUNGEECORD));
        getLogger().info("Sync method: " + syncSettingsManager.getMethod());
        getLogger().info("Proxy status: " + proxyManager.getStatus());
        getLogger().info("Discord chat bridge: " + settingsManager.is(DISCORDCHAT_ENABLE));
        getLogger().info("Discord chat debug: " + settingsManager.is(DISCORDCHAT_DEBUG));
        if (syncSettingsManager.getMethod() == SyncMethod.REDIS) {
            getLogger().info("Redis channel: " + syncSettingsManager.getRedisChannel());
        }
        getLogger().info("HEX support: " + ChatUtils.HEX_COLOR_SUPPORT);
        getLogger().info("Help us translate SimpleClans to your language! " +
                "Access https://crowdin.com/project/simpleclans/");
    }

    private void registerEvents() {
        PluginManager pm = getServer().getPluginManager();
        pm.registerEvents(new PlayerDeath(this), this);
        pm.registerEvents(new SCPlayerListener(this), this);
        pm.registerEvents(new InventoryController(), this);
        pm.registerEvents(new TamableMobsSharing(this), this);
        pm.registerEvents(new PvPOnlyInWar(this), this);
        pm.registerEvents(new FriendlyFire(this), this);
        pm.registerEvents(new ClanThreadSyncListener(this), this);
        pm.registerEvents(new GlobalBroadcastListener(this), this);
    }

    private void hookIntoPAPI() {
        if (getPluginManager().getPlugin("PlaceholderAPI") != null) {
            getLogger().info("PlaceholderAPI found. Registering hook...");
            new SimpleClansExpansion(this).register();
        }
    }

    private void startMetrics() {
        Metrics metrics = new Metrics(this, 7131);
        SettingsManager sm = getSettingsManager();
        ClanManager cm = getClanManager();
        String on = "enabled";
        String off = "disabled";
        metrics.addCustomChart(new SingleLineChart("clans", () -> cm.getClans().size()));
        metrics.addCustomChart(new SingleLineChart("clan_players", () -> cm.getAllClanPlayers().size()));
        metrics.addCustomChart(new SimplePie("language", () -> sm.getLanguage().toString()));
        metrics.addCustomChart(new SimplePie("machine_language", () -> Locale.getDefault().toString()));
        metrics.addCustomChart(new SimplePie("language_chooser", () -> sm.is(LANGUAGE_SELECTOR) ? on : off));
        metrics.addCustomChart(new SimplePie("database", () -> syncSettingsManager.isMainMysqlEnabled() ? "MySQL" : "SQLite"));
        metrics.addCustomChart(new SimplePie("save_periodically", () -> sm.is(PERFORMANCE_SAVE_PERIODICALLY) ? on : off));
        metrics.addCustomChart(new SimplePie("save_interval", () -> sm.getString(PERFORMANCE_SAVE_INTERVAL)));
        metrics.addCustomChart(new SimplePie("upkeep", () -> sm.is(ECONOMY_UPKEEP_ENABLED) ? on : off));
        metrics.addCustomChart(new SimplePie("member_fee", () -> sm.is(ECONOMY_MEMBER_FEE_ENABLED) ? on : off));
        metrics.addCustomChart(new SimplePie("rejoin_cooldown", () -> sm.is(ENABLE_REJOIN_COOLDOWN) ? on : off));
        metrics.addCustomChart(new SimplePie("clan_verification", () -> sm.is(REQUIRE_VERIFICATION) ? on : off));
        metrics.addCustomChart(new SimplePie("money_per_kill", () -> sm.is(ECONOMY_MONEY_PER_KILL) ? on : off));
        metrics.addCustomChart(new SimplePie("threads", () -> sm.is(PERFORMANCE_USE_THREADS) ? on : off));
        metrics.addCustomChart(new SimplePie("bungeecord", () -> sm.is(PERFORMANCE_USE_BUNGEECORD) ? on : off));
        metrics.addCustomChart(new SimplePie("discord_chat", () -> sm.is(DISCORDCHAT_ENABLE) ? on : off));
        metrics.addCustomChart(new SimplePie("default_rank", () -> sm.getString(CLAN_DEFAULT_RANK).isEmpty() ? off : on));
    }

    private void startLeagueLifecycleTask() {
        LeagueManager leagueManager = getLeagueManager();
        if (leagueManager != null && leagueManager.isEnabled()) {
            new LeagueTask(leagueModule).start();
        }
    }

    private void startTasks() {
        if (EconomyTaskGate.shouldStartMemberFee(
                getSettingsManager().is(ECONOMY_MEMBER_FEE_ENABLED),
                getSyncSettingsManager().isEconomyMaster())) {
            new CollectFeeTask().start();
        }
        if (getSettingsManager().is(ECONOMY_UPKEEP_ENABLED)) {
            new UpkeepWarningTask().start();
        }
        if (EconomyTaskGate.shouldStartUpkeep(
                getSettingsManager().is(ECONOMY_UPKEEP_ENABLED),
                getSyncSettingsManager().isEconomyMaster())) {
            new CollectUpkeepTask().start();
        }
        if (getSettingsManager().is(PERFORMANCE_HEAD_CACHING)) {
            new PlayerHeadCacheTask(this).start();
        }
        if (getLeagueManager() != null && getLeagueManager().isEnabled()
                && leagueModule != null && leagueModule.getRole() == LeagueRole.CORE) {
            new LeagueTask(leagueModule).start();
        }
        if (getSettingsManager().is(ECONOMY_BANK_HISTORY_ENABLED)) {
            new BankHistoryCleanupTask().start();
        }
    }

    @Override
    public void onDisable() {
        // Reverse of events/league bootstrap: invalidate ops, clear mirrors, unregister service,
        // close store/directory, stop proxy, close league module. Partial bootstrap must not NPE.
        if (activeClanService != null) {
            getServer().getServicesManager().unregister(ActiveClanService.class, activeClanService);
            activeClanService = null;
        }
        if (activeClanMirrorRegistry != null) {
            activeClanMirrorRegistry.clear();
            activeClanMirrorRegistry = null;
        }
        closeQuietly(activeClanSelectionStore);
        activeClanSelectionStore = null;
        closeQuietly(remoteClanDirectory);
        remoteClanDirectory = null;
        for (EventClanStateObserver observer : eventClanObservers.values()) {
            closeQuietly(observer);
        }
        eventClanObservers.clear();
        closeQuietly(clanStateRuntime);
        clanStateRuntime = null;

        if (leagueModule != null) {
            leagueModule.close();
        }
        if (getProxyManager() != null) {
            getProxyManager().stop();
        }
        if (runtime == ClanRuntime.FULL && getStorageManager() != null) {
            getStorageManager().closeConnection();
        }
        if (runtime == ClanRuntime.FULL && getPermissionsManager() != null) {
            getPermissionsManager().savePermissions();
        }
        if (getSettingsManager() != null) {
            getSettingsManager().loadAndSave();
        }
    }

    private static void closeQuietly(@Nullable AutoCloseable closeable) {
        if (closeable == null) {
            return;
        }
        try {
            closeable.close();
        } catch (Exception ignored) {
            // shutdown must continue
        }
    }

    /**
     * @return the clanManager
     */
    public ClanManager getClanManager() {
        return clanManager;
    }

    /**
     * @return the requestManager
     */
    public RequestManager getRequestManager() {
        return requestManager;
    }

    /**
     * @return the storageManager
     */
    public StorageManager getStorageManager() {
        return storageManager;
    }

    /**
     * @return the settingsManager
     */
    public SettingsManager getSettingsManager() {
        return settingsManager;
    }

    public LeagueSettingsManager getLeagueSettingsManager() {
        return leagueSettingsManager;
    }

    /**
     * @return the permissionsManager
     */
    @NotNull
    public PermissionsManager getPermissionsManager() {
        return permissionsManager;
    }

    public SCCommandManager getCommandManager() {
        return commandManager;
    }

    public ProtectionManager getProtectionManager() {
        return protectionManager;
    }

    public ChatManager getChatManager() {
        return chatManager;
    }

    public ProxyManager getProxyManager() {
        return proxyManager;
    }

    public SyncSettingsManager getSyncSettingsManager() {
        return syncSettingsManager;
    }

    public LeagueManager getLeagueManager() {
        return leagueModule == null ? null : leagueModule.getManager();
    }

    @Nullable
    public LeaguePointsService getLeaguePointsService() {
        return leagueModule == null ? null : leagueModule.getPointsService();
    }

    @Nullable
    public LeagueGroupRegistry getLeagueGroupRegistry() {
        return leagueModule == null ? null : leagueModule.getGroupRegistry();
    }

    public LeagueModule getLeagueModule() {
        return leagueModule;
    }

    public boolean isLeagueOnly() {
        return runtime == ClanRuntime.LEAGUE_ONLY;
    }

    public ClanRuntime getRuntime() {
        return runtime;
    }

    public LeagueRole getLeagueRole() {
        return syncSettingsManager.getLeagueRole();
    }

    @Nullable
    public ActiveClanService getActiveClanService() {
        return activeClanService;
    }

    @Nullable
    public ClanStateRuntime getClanStateRuntime() {
        return clanStateRuntime;
    }

    @Nullable
    public ClanStateService getClanStateService() {
        return clanStateRuntime == null ? null : clanStateRuntime.getService();
    }

    private void startEventClanObservers() {
        if (remoteClanDirectory == null) {
            return;
        }
        String serverId = syncSettingsManager.getServerId();
        String buildFingerprint = getDescription().getVersion();
        Duration leaseTtl = Duration.ofSeconds(Math.max(syncSettingsManager.getPresenceTtlSeconds(), 30));
        for (String groupId : syncSettingsManager.getClanSources().keySet()) {
            try {
                ClanStateTransport transport = createEventObserverTransport(groupId, serverId, buildFingerprint, leaseTtl);
                EventClanStateObserver observer = new EventClanStateObserver(
                        groupId,
                        serverId,
                        buildFingerprint,
                        net.sacredlabyrinth.phaed.simpleclans.state.StateEvent.SCHEMA_VERSION,
                        transport,
                        remoteClanDirectory,
                        activeClanMirrorRegistry,
                        new BukkitMainThreadExecutor(this));
                observer.start();
                eventClanObservers.put(groupId, observer);
            } catch (Exception ex) {
                getLogger().log(Level.SEVERE, "Failed to start event clan observer for group " + groupId, ex);
            }
        }
    }

    private ClanStateTransport createEventObserverTransport(
            String groupId,
            String serverId,
            String buildFingerprint,
            Duration leaseTtl) {
        if (syncSettingsManager.getMethod() == SyncMethod.REDIS
                && !syncSettingsManager.getRedisUri().trim().isEmpty()) {
            JedisPool pool = new JedisPool(URI.create(syncSettingsManager.getRedisUri().trim()));
            return new RedisStreamClanStateTransport(
                    pool,
                    groupId,
                    serverId,
                    buildFingerprint,
                    net.sacredlabyrinth.phaed.simpleclans.state.StateEvent.SCHEMA_VERSION,
                    leaseTtl,
                    Duration.ofMillis(250));
        }
        return new LocalClanStateTransport();
    }

    /**
     * Persists ephemeral clan-player chat state when the runtime supports durable storage.
     * <ul>
     *     <li>{@link ClanRuntime#FULL} — delegates to {@link ClanStateMutationBridge#applyUpdatePlayer}</li>
     *     <li>{@link ClanRuntime#EVENTS} — documented no-op; channel/mute are ephemeral on mirrors</li>
     * </ul>
     * No other mutators receive a no-op; only chat channel/mute persistence uses this hook.
     */
    public void persistClanPlayerStateIfSupported(@NotNull ClanPlayer clanPlayer) {
        if (runtime != ClanRuntime.FULL) {
            return;
        }
        ClanStateMutationBridge.runBlocking(this, ClanStateMutationBridge.applyUpdatePlayer(this, clanPlayer));
    }

    public GlobalBroadcastService getGlobalBroadcastService() {
        return globalBroadcastService;
    }

    @NotNull
    public MenuManager getMenuManager() {
        return menuManager;
    }

    private ProxyManager createProxyManager() {
        for (String warning : syncSettingsManager.validate(settingsManager)) {
            getLogger().warning(warning);
        }
        SyncMethod method = syncSettingsManager.getMethod();
        if (method == SyncMethod.BUNGEECORD || settingsManager.is(PERFORMANCE_USE_BUNGEECORD)) {
            return new BungeeManager(this);
        }
        if (method == SyncMethod.REDIS) {
            return new RedisManager(this);
        }
        return new NoOpProxyManager(syncSettingsManager.getServerId());
    }

    public BankLogger getBankLogger() {
        return bankLogger;
    }

    public ClanBankService getClanBankService() {
        return clanBankService;
    }

    /**
     * @param key the path within the language file
     * @return the lang
     */
    @Deprecated
    public String getLang(@NotNull String key) {
        return getLang(key, null);
    }

    @Deprecated
    public String getLang(@NotNull String key, @Nullable Player player) {
        return lang(key, player);
    }

    @Nullable
    public static String optionalLang(@NotNull String key, @Nullable ClanPlayer clanPlayer, Object... arguments) {
        Locale locale = instance.getSettingsManager().getLanguage();
        if (clanPlayer != null && clanPlayer.getLocale() != null && instance.getSettingsManager().is(LANGUAGE_SELECTOR)) {
            locale = clanPlayer.getLocale();
        }

        String lang = languageResource.getLang(key, locale);
        if (lang == null) {
            return null;
        }
        String message = ChatUtils.parseColors(lang);
        // contains acf placeholders like {commandprefix}
        if (ACF_PLACEHOLDER_PATTERN.matcher(message).find()) {
            return message;
        }
        return MessageFormat.format(message, arguments);
    }

    @Nullable
    public static String optionalLang(@NotNull String key, @Nullable Player player, Object... arguments) {
        ClanPlayer clanPlayer = null;
        if (player != null && instance != null && instance.getClanManager() != null) {
            clanPlayer = instance.getClanManager().getAnyClanPlayer(player.getUniqueId());
        }
        return optionalLang(key, clanPlayer, arguments);
    }

    @NotNull
    public static String lang(@NotNull String key, @Nullable Player player, Object... arguments) {
        String lang = optionalLang(key, player, arguments);
        return (lang == null) ? key : lang;
    }

    @NotNull
    public static String lang(@NotNull String key, @Nullable ClanPlayer clanPlayer, Object... arguments) {
        String lang = optionalLang(key, clanPlayer, arguments);
        return (lang == null) ? key : lang;
    }

    @NotNull
    public static String lang(@NotNull String key, @Nullable CommandSender sender, Object... arguments) {
        if (sender instanceof Player) {
            return lang(key, (Player) sender, arguments);
        } else {
            return lang(key, (Player) null, arguments);
        }
    }

    @NotNull
    public static String lang(@NotNull String key, @Nullable BukkitCommandIssuer issuer, Object... arguments) {
        if (issuer != null) {
            return lang(key, issuer.getIssuer(), arguments);
        }
        return lang(key, arguments);
    }

    @NotNull
    public static String lang(@NotNull String key, Object... arguments) {
        return lang(key, (Player) null, arguments);
    }

    public TeleportManager getTeleportManager() {
        return teleportManager;
    }

    @Deprecated
    public List<String> getMessages() {
        return messages;
    }

    @Deprecated
    public boolean hasUUID() {
        return this.hasUUID;
    }

    @Deprecated
    public void setUUID(boolean trueOrFalse) {
        this.hasUUID = trueOrFalse;
    }

    public TagValidator getTagValidator() {
        return tagValidator;
    }
}

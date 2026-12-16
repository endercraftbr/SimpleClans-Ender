package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueGroupRegistry;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeaguePointsService;
import net.sacredlabyrinth.phaed.simpleclans.managers.LeagueManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SyncSettingsManager;
import org.bukkit.Bukkit;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicePriority;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Level;


public final class LeagueModule implements AutoCloseable {

    private final SimpleClans plugin;
    private final LeagueRole role;
    @Nullable
    private final LeagueStorage.Backend testBackend;
    @Nullable
    private LeagueDatabase database;
    @Nullable
    private LeagueStorage storage;
    @Nullable
    private LeagueManager manager;
    @Nullable
    private ConfiguredLeagueGroupRegistry groupRegistry;
    @Nullable
    private DefaultLeaguePointsService pointsService;
    @Nullable
    private ExecutorService executor;
    private final Object lifecycleLock = new Object();
    private boolean available;

    public LeagueModule(SimpleClans plugin) {
        this(plugin, null);
    }

    LeagueModule(SimpleClans plugin, @Nullable LeagueStorage.Backend testBackend) {
        this.plugin = plugin;
        this.role = plugin.getSyncSettingsManager().getLeagueRole();
        this.testBackend = testBackend;
    }

    public LeagueRole getRole() {
        return role;
    }

    public boolean isAvailable() {
        return available;
    }

    @Nullable
    public LeagueManager getManager() {
        return manager;
    }

    @Nullable
    public LeaguePointsService getPointsService() {
        return pointsService;
    }

    @Nullable
    public LeagueGroupRegistry getGroupRegistry() {
        return groupRegistry;
    }

    public Object getLifecycleLock() {
        return lifecycleLock;
    }

    @Nullable
    public ExecutorService getExecutor() {
        return executor;
    }

    public boolean start() {
        if (!plugin.getLeagueSettingsManager().isEnabled()) {
            plugin.getLogger().info("League module disabled by config");
            return false;
        }

        try {
            LeagueStorage.Backend backend = openBackend();
            if (backend == null) {
                return false;
            }
            this.storage = new LeagueStorage(backend);
            this.groupRegistry = new ConfiguredLeagueGroupRegistry(plugin.getLeagueSettingsManager());
            this.manager = new LeagueManager(plugin, storage,
                    new LeaguePeriodCalculator(LeagueManager.resolveZone(plugin),
                            java.time.Clock.system(LeagueManager.resolveZone(plugin))),
                    new LeagueRankingCalculator(),
                    groupRegistry);
            this.executor = Executors.newSingleThreadExecutor(new java.util.concurrent.ThreadFactory() {
                @Override
                public Thread newThread(Runnable runnable) {
                    Thread thread = new Thread(runnable, "SimpleClans-League");
                    thread.setDaemon(true);
                    return thread;
                }
            });
            this.pointsService = new DefaultLeaguePointsService(plugin, storage, executor,
                    groupRegistry, new DefaultLeaguePointsService.MonthlyPeriodEnsurer() {
                        @Override
                        public LeaguePeriod ensureCurrentMonthlyPeriod() {
                            synchronized (lifecycleLock) {
                                return manager.ensureCurrentMonthlyPeriod();
                            }
                        }
                    }, new java.util.function.Consumer<DefaultLeaguePointsService.LeaguePointsUpdate>() {
                        @Override
                        public void accept(DefaultLeaguePointsService.LeaguePointsUpdate update) {
                            if (plugin.getProxyManager() != null) {
                                plugin.getProxyManager().sendLeaguePointsUpdate(update.getPeriodSlug(),
                                        update.getGroupId(), update.getClanId());
                            }
                        }
                    });
            registerServices();
            available = true;
            plugin.getLogger().info("League module started as " + role.name().toLowerCase());
            return true;
        } catch (Exception ex) {
            plugin.getLogger().log(Level.SEVERE, "League module failed to start", ex);
            close();
            return false;
        }
    }

    @Nullable
    private LeagueStorage.Backend openBackend() {
        if (testBackend != null) {
            if (role == LeagueRole.CORE) {
                new LeagueStorage(testBackend).createTables();
            } else if (!schemaPresent(testBackend)) {
                plugin.getLogger().severe("League global schema is missing; league disabled on this node");
                return null;
            }
            return testBackend;
        }

        SyncSettingsManager sync = plugin.getSyncSettingsManager();
        LeagueDatabase leagueDatabase = new LeagueDatabase(sync);
        if (role == LeagueRole.CORE) {
            try {
                leagueDatabase.createSchema();
            } catch (Exception ex) {
                plugin.getLogger().log(Level.SEVERE, "Unable to create league schema", ex);
                return null;
            }
        } else if (!leagueDatabase.validateSchema()) {
            plugin.getLogger().severe("League global schema is missing or unreachable; league disabled on this node");
            return null;
        }
        this.database = leagueDatabase;
        return leagueDatabase;
    }

    private boolean schemaPresent(LeagueStorage.Backend backend) {
        try {
            new LeagueStorage(backend).findRecentPeriods(1);
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private void registerServices() {
        if (pointsService == null || groupRegistry == null || Bukkit.getServer() == null) {
            return;
        }
        Bukkit.getServicesManager().register(LeaguePointsService.class, pointsService, plugin, ServicePriority.Normal);
        Bukkit.getServicesManager().register(LeagueGroupRegistry.class, groupRegistry, plugin, ServicePriority.Normal);
    }

    private void unregisterServices() {
        if (Bukkit.getServer() == null) {
            return;
        }
        RegisteredServiceProvider<LeaguePointsService> points = Bukkit.getServicesManager()
                .getRegistration(LeaguePointsService.class);
        if (points != null && points.getProvider() == pointsService) {
            Bukkit.getServicesManager().unregister(pointsService);
        }
        RegisteredServiceProvider<LeagueGroupRegistry> groups = Bukkit.getServicesManager()
                .getRegistration(LeagueGroupRegistry.class);
        if (groups != null && groups.getProvider() == groupRegistry) {
            Bukkit.getServicesManager().unregister(groupRegistry);
        }
    }

    @Override
    public void close() {
        available = false;
        unregisterServices();
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
        if (database != null) {
            try {
                database.close();
            } catch (Exception ignored) {
            }
            database = null;
        }
        pointsService = null;
        manager = null;
        groupRegistry = null;
        storage = null;
    }
}

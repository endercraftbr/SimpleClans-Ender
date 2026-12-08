package net.endercraft.clanleague;

import co.aikar.commands.PaperCommandManager;
import net.endercraft.clanleague.api.LeagueGroupRegistry;
import net.endercraft.clanleague.api.LeaguePointsService;
import net.endercraft.clanleague.api.LeagueQueryService;
import net.endercraft.clanleague.commands.LeagueAdminCommands;
import net.endercraft.clanleague.commands.LeaguePointsCommands;
import net.endercraft.clanleague.config.LeagueSettings;
import net.endercraft.clanleague.domain.LeaguePeriodCalculator;
import net.endercraft.clanleague.redis.LeagueInvalidateEvent;
import net.endercraft.clanleague.redis.LeagueRedisBus;
import net.endercraft.clanleague.service.ConfiguredLeagueGroupRegistry;
import net.endercraft.clanleague.service.DefaultLeaguePointsService;
import net.endercraft.clanleague.service.DefaultLeagueQueryService;
import net.endercraft.clanleague.service.LeagueManager;
import net.endercraft.clanleague.storage.LeagueDatabase;
import net.endercraft.clanleague.storage.LeagueStorage;
import org.bukkit.Bukkit;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Nullable;

import java.time.ZoneId;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

public final class ClanLeaguePlugin extends JavaPlugin {

    @Nullable
    private LeagueStorage.Backend testBackend;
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
    private DefaultLeagueQueryService queryService;
    @Nullable
    private ExecutorService executor;
    @Nullable
    private LeagueRedisBus redisBus;
    @Nullable
    private ScheduledExecutorService maintenanceTask;
    @Nullable
    private PaperCommandManager commandManager;
    private LeagueSettings settings;
    private boolean available;

    public ClanLeaguePlugin() {
    }

    ClanLeaguePlugin(@Nullable LeagueStorage.Backend testBackend) {
        this.testBackend = testBackend;
    }

    void setSettingsForTest(LeagueSettings settings) {
        this.settings = settings;
    }

    @Override
    public void onEnable() {
        saveDefaultConfig();
        try {
            settings = LeagueSettings.load(getConfig());
        } catch (RuntimeException ex) {
            getLogger().log(Level.SEVERE, "Invalid ClanLeague configuration", ex);
            return;
        }
        if (!bootstrap()) {
            getLogger().severe("ClanLeague failed to start");
        }
    }

    @Override
    public void onDisable() {
        shutdown();
    }

    public boolean isAvailable() {
        return available;
    }

    public LeagueRole getRole() {
        return settings == null ? LeagueRole.NODE : settings.getRole();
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
    public LeagueQueryService getQueryService() {
        return queryService;
    }

    @Nullable
    public LeagueGroupRegistry getGroupRegistry() {
        return groupRegistry;
    }

    boolean bootstrap() {
        try {
            LeagueStorage.Backend backend = openBackend();
            if (backend == null) {
                return false;
            }
            this.storage = new LeagueStorage(backend);
            this.groupRegistry = new ConfiguredLeagueGroupRegistry(settings);
            ZoneId zone = LeagueManager.resolveZone(settings.getTimeZone());
            LeaguePeriodCalculator calculator = new LeaguePeriodCalculator(zone,
                    java.time.Clock.system(zone));
            this.manager = new LeagueManager(getLogger(), settings.getRole(), storage, calculator,
                    settings.getMonthlyDisplayNameFormat(), zone, new java.util.function.Consumer<String>() {
                        @Override
                        public void accept(String slug) {
                            publishPeriodInvalidation(slug);
                        }
                    });
            this.executor = Executors.newSingleThreadExecutor(new java.util.concurrent.ThreadFactory() {
                @Override
                public Thread newThread(Runnable runnable) {
                    Thread thread = new Thread(runnable, "ClanLeague-Worker");
                    thread.setDaemon(true);
                    return thread;
                }
            });
            this.queryService = new DefaultLeagueQueryService(storage, manager);
            this.pointsService = new DefaultLeaguePointsService(getLogger(), executor, storage,
                    groupRegistry, settings.getRole(), settings.getGroupId(), settings.getServerId(), zone,
                    new DefaultLeaguePointsService.MonthlyPeriodEnsurer() {
                        @Override
                        public net.endercraft.clanleague.domain.LeaguePeriod ensureCurrentMonthlyPeriod() {
                            return manager.ensureCurrentMonthlyPeriod();
                        }
                    }, new java.util.function.Consumer<DefaultLeaguePointsService.LeaguePointsUpdate>() {
                        @Override
                        public void accept(DefaultLeaguePointsService.LeaguePointsUpdate update) {
                            publishPointsInvalidation(update.getPeriodSlug(), update.getGroupId(), update.getClanId());
                        }
                    });
            if (settings.getRole() == LeagueRole.CORE) {
                manager.ensureCurrentMonthlyPeriod();
                if (testBackend == null) {
                    scheduleMaintenance();
                }
            }
            if (testBackend == null) {
                registerServices();
                registerCommands();
                startRedisIfEnabled();
            }
            available = true;
            getLogger().info("ClanLeague started as " + settings.getRole().name().toLowerCase());
            return true;
        } catch (Exception ex) {
            getLogger().log(Level.SEVERE, "ClanLeague bootstrap failed", ex);
            shutdown();
            return false;
        }
    }

    @Nullable
    private LeagueStorage.Backend openBackend() {
        if (testBackend != null) {
            if (settings.getRole() == LeagueRole.CORE) {
                new LeagueStorage(testBackend).createTables();
            } else if (!new LeagueStorage(testBackend).schemaReady()) {
                getLogger().severe("League global schema is missing; ClanLeague disabled on this node");
                return null;
            }
            return testBackend;
        }
        LeagueDatabase leagueDatabase = new LeagueDatabase(settings);
        if (settings.getRole() == LeagueRole.CORE) {
            try {
                new LeagueStorage(leagueDatabase).createTables();
            } catch (Exception ex) {
                getLogger().log(Level.SEVERE, "Unable to create league schema", ex);
                return null;
            }
        } else if (!leagueDatabase.validateSchema()) {
            getLogger().severe("League global schema is missing or unreachable; ClanLeague disabled on this node");
            return null;
        }
        this.database = leagueDatabase;
        return leagueDatabase;
    }

    private void registerServices() {
        if (pointsService == null || queryService == null || groupRegistry == null) {
            return;
        }
        Bukkit.getServicesManager().register(LeaguePointsService.class, pointsService, this, ServicePriority.Normal);
        Bukkit.getServicesManager().register(LeagueQueryService.class, queryService, this, ServicePriority.Normal);
        Bukkit.getServicesManager().register(LeagueGroupRegistry.class, groupRegistry, this, ServicePriority.Normal);
    }

    private void unregisterServices() {
        unregisterIfProvider(LeaguePointsService.class, pointsService);
        unregisterIfProvider(LeagueQueryService.class, queryService);
        unregisterIfProvider(LeagueGroupRegistry.class, groupRegistry);
    }

    private <T> void unregisterIfProvider(Class<T> type, @Nullable Object provider) {
        if (provider == null) {
            return;
        }
        RegisteredServiceProvider<T> registration = Bukkit.getServicesManager().getRegistration(type);
        if (registration != null && registration.getProvider() == provider) {
            Bukkit.getServicesManager().unregister(provider);
        }
    }

    private void registerCommands() {
        if (commandManager != null) {
            return;
        }
        commandManager = new PaperCommandManager(this);
        commandManager.getCommandCompletions().registerAsyncCompletion("leaguescopes",
                c -> java.util.Arrays.asList("MONTHLY", "SEASON", "BOTH"));
        commandManager.registerCommand(new LeaguePointsCommands());
        if (settings.getRole() == LeagueRole.CORE) {
            commandManager.registerCommand(new LeagueAdminCommands());
        }
    }

    private void scheduleMaintenance() {
        if (manager == null) {
            return;
        }
        final LeagueManager leagueManager = manager;
        maintenanceTask = Executors.newSingleThreadScheduledExecutor(new java.util.concurrent.ThreadFactory() {
            @Override
            public Thread newThread(Runnable runnable) {
                Thread thread = new Thread(runnable, "ClanLeague-Maintenance");
                thread.setDaemon(true);
                return thread;
            }
        });
        maintenanceTask.scheduleWithFixedDelay(new Runnable() {
            @Override
            public void run() {
                try {
                    leagueManager.promoteScheduledSeasons();
                } catch (RuntimeException ex) {
                    getLogger().log(Level.SEVERE, "League maintenance failed", ex);
                }
            }
        }, 60L, 180L, TimeUnit.SECONDS);
    }

    private void startRedisIfEnabled() {
        if (!settings.isRedisEnabled() || testBackend != null) {
            return;
        }
        redisBus = new LeagueRedisBus(getLogger(), settings);
        redisBus.start(new java.util.function.Consumer<LeagueInvalidateEvent>() {
            @Override
            public void accept(LeagueInvalidateEvent event) {
                if (queryService == null) {
                    return;
                }
                if (event.getKind() == LeagueInvalidateEvent.Kind.PERIOD) {
                    queryService.invalidatePeriod(event.getPeriodSlug());
                } else {
                    queryService.invalidatePoints(event.getPeriodSlug(), event.getGroupId(), event.getClanId());
                }
            }
        });
    }

    private void publishPointsInvalidation(String periodSlug, String groupId, long clanId) {
        if (queryService != null) {
            queryService.invalidatePoints(periodSlug, groupId, clanId);
        }
        if (redisBus != null) {
            redisBus.publishPoints(periodSlug, groupId, clanId);
        }
    }

    private void publishPeriodInvalidation(String periodSlug) {
        if (queryService != null) {
            queryService.invalidatePeriod(periodSlug);
        }
        if (redisBus != null) {
            redisBus.publishPeriod(periodSlug);
        }
    }

    void shutdown() {
        available = false;
        if (maintenanceTask != null) {
            maintenanceTask.shutdownNow();
            maintenanceTask = null;
        }
        unregisterServices();
        if (commandManager != null) {
            commandManager.unregisterCommands();
            commandManager = null;
        }
        if (redisBus != null) {
            redisBus.close();
            redisBus = null;
        }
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
        queryService = null;
        manager = null;
        groupRegistry = null;
        storage = null;
    }
}

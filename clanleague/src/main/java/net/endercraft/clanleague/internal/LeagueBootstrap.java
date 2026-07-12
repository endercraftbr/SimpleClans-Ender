package net.endercraft.clanleague.internal;

import net.endercraft.clanleague.LeagueRole;
import net.endercraft.clanleague.config.LeagueSettings;
import net.endercraft.clanleague.domain.LeaguePeriodCalculator;
import net.endercraft.clanleague.service.ConfiguredLeagueGroupRegistry;
import net.endercraft.clanleague.service.DefaultLeaguePointsService;
import net.endercraft.clanleague.service.DefaultLeagueQueryService;
import net.endercraft.clanleague.service.LeagueManager;
import net.endercraft.clanleague.storage.LeagueDatabase;
import net.endercraft.clanleague.storage.LeagueStorage;

import java.time.ZoneId;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Logger;

public final class LeagueBootstrap {

    private final Logger logger;
    private final LeagueSettings settings;
    private final LeagueStorage.Backend testBackend;
    private LeagueDatabase database;
    private LeagueStorage storage;
    private LeagueManager manager;
    private ConfiguredLeagueGroupRegistry groupRegistry;
    private DefaultLeaguePointsService pointsService;
    private DefaultLeagueQueryService queryService;
    private ExecutorService executor;
    private boolean available;

    public LeagueBootstrap(Logger logger, LeagueSettings settings, LeagueStorage.Backend testBackend) {
        this.logger = logger;
        this.settings = settings;
        this.testBackend = testBackend;
    }

    public boolean start() {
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
            this.manager = new LeagueManager(logger, settings.getRole(), storage, calculator,
                    settings.getMonthlyDisplayNameFormat(), zone, null);
            this.executor = Executors.newSingleThreadExecutor(new java.util.concurrent.ThreadFactory() {
                @Override
                public Thread newThread(Runnable runnable) {
                    Thread thread = new Thread(runnable, "ClanLeague-Worker");
                    thread.setDaemon(true);
                    return thread;
                }
            });
            this.queryService = new DefaultLeagueQueryService(storage, manager);
            this.pointsService = new DefaultLeaguePointsService(logger, executor, storage,
                    groupRegistry, settings.getRole(), settings.getGroupId(), settings.getServerId(), zone,
                    new DefaultLeaguePointsService.MonthlyPeriodEnsurer() {
                        @Override
                        public net.endercraft.clanleague.domain.LeaguePeriod ensureCurrentMonthlyPeriod() {
                            return manager.ensureCurrentMonthlyPeriod();
                        }
                    }, null);
            if (settings.getRole() == LeagueRole.CORE) {
                manager.ensureCurrentMonthlyPeriod();
            }
            available = true;
            return true;
        } catch (Exception ex) {
            shutdown();
            return false;
        }
    }

    public void shutdown() {
        available = false;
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

    public boolean isAvailable() {
        return available;
    }

    public LeagueStorage getStorage() {
        return storage;
    }

    public DefaultLeaguePointsService getPointsService() {
        return pointsService;
    }

    public DefaultLeagueQueryService getQueryService() {
        return queryService;
    }

    public LeagueManager getManager() {
        return manager;
    }

    private LeagueStorage.Backend openBackend() {
        if (testBackend != null) {
            if (settings.getRole() == LeagueRole.CORE) {
                new LeagueStorage(testBackend).createTables();
            } else if (!new LeagueStorage(testBackend).schemaReady()) {
                logger.severe("League global schema is missing; ClanLeague disabled on this node");
                return null;
            }
            return testBackend;
        }
        LeagueDatabase leagueDatabase = new LeagueDatabase(settings);
        if (settings.getRole() == LeagueRole.CORE) {
            try {
                new LeagueStorage(leagueDatabase).createTables();
            } catch (Exception ex) {
                logger.severe("Unable to create league schema");
                return null;
            }
        } else if (!leagueDatabase.validateSchema()) {
            logger.severe("League global schema is missing or unreachable; ClanLeague disabled on this node");
            return null;
        }
        this.database = leagueDatabase;
        return leagueDatabase;
    }
}

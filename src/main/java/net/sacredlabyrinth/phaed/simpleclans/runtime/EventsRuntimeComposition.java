package net.sacredlabyrinth.phaed.simpleclans.runtime;

import net.sacredlabyrinth.phaed.simpleclans.economy.ClanBankService;
import net.sacredlabyrinth.phaed.simpleclans.managers.ProtectionManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.RequestManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.StorageManager;
import net.sacredlabyrinth.phaed.simpleclans.tasks.CollectFeeTask;
import net.sacredlabyrinth.phaed.simpleclans.tasks.SaveDataTask;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure composition plan for the {@link ClanRuntime#EVENTS} bootstrap.
 * Used by tests and by {@code SimpleClans#startEventsRuntime} so the allowlist
 * cannot silently grow into a full-clan runtime.
 */
public final class EventsRuntimeComposition {

    public enum StartupPath {
        FULL,
        LEAGUE_ONLY,
        EVENTS
    }

    public enum Component {
        SETTINGS,
        SYNC,
        LANGUAGE,
        LEAGUE_MODULE,
        REMOTE_DIRECTORY,
        SELECTION_STORE,
        MIRROR_CLAN_MANAGER,
        ACTIVE_CLAN_SERVICE,
        BUKKIT_PERMISSIONS,
        LOCAL_CHAT,
        MENUS,
        LEAGUE_REDIS,
        STORAGE_MANAGER,
        CLAN_BANK,
        REQUEST_MANAGER,
        PROTECTION_MANAGER,
        NORMAL_TASKS,
        PROXY_CLAN_SYNC,
        DISCORD
    }

    private static final Set<Component> EVENTS_ENABLED = EnumSet.of(
            Component.SETTINGS,
            Component.SYNC,
            Component.LANGUAGE,
            Component.LEAGUE_MODULE,
            Component.REMOTE_DIRECTORY,
            Component.SELECTION_STORE,
            Component.MIRROR_CLAN_MANAGER,
            Component.ACTIVE_CLAN_SERVICE,
            Component.BUKKIT_PERMISSIONS,
            Component.LOCAL_CHAT,
            Component.MENUS,
            Component.LEAGUE_REDIS
    );

    private static final Map<Class<?>, Component> CLASS_TO_COMPONENT;

    static {
        Map<Class<?>, Component> map = new HashMap<>();
        map.put(StorageManager.class, Component.STORAGE_MANAGER);
        map.put(ClanBankService.class, Component.CLAN_BANK);
        map.put(RequestManager.class, Component.REQUEST_MANAGER);
        map.put(ProtectionManager.class, Component.PROTECTION_MANAGER);
        map.put(SaveDataTask.class, Component.NORMAL_TASKS);
        map.put(CollectFeeTask.class, Component.NORMAL_TASKS);
        CLASS_TO_COMPONENT = Collections.unmodifiableMap(map);
    }

    private final Set<Component> enabled;

    private EventsRuntimeComposition(Set<Component> enabled) {
        this.enabled = Collections.unmodifiableSet(EnumSet.copyOf(enabled));
    }

    public static EventsRuntimeComposition planned() {
        return new EventsRuntimeComposition(EVENTS_ENABLED);
    }

    public static StartupPath resolveStartupPath(ClanRuntime runtime) {
        Objects.requireNonNull(runtime, "runtime");
        switch (runtime) {
            case FULL:
                return StartupPath.FULL;
            case LEAGUE_ONLY:
                return StartupPath.LEAGUE_ONLY;
            case EVENTS:
                return StartupPath.EVENTS;
            default:
                throw new IllegalArgumentException("Unknown runtime: " + runtime);
        }
    }

    /**
     * Active-clan subsystem failure must leave the component unavailable with an
     * actionable log; it must never fall through to {@link StartupPath#FULL}.
     */
    public static boolean escalatesToFullOnActiveClanFailure() {
        return false;
    }

    public boolean includesComponent(Component component) {
        return enabled.contains(Objects.requireNonNull(component, "component"));
    }

    public boolean includes(Class<?> type) {
        Component component = CLASS_TO_COMPONENT.get(Objects.requireNonNull(type, "type"));
        if (component == null) {
            return false;
        }
        return enabled.contains(component);
    }
}

package net.sacredlabyrinth.phaed.simpleclans.runtime;

import net.sacredlabyrinth.phaed.simpleclans.economy.ClanBankService;
import net.sacredlabyrinth.phaed.simpleclans.managers.ProtectionManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.RequestManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.StorageManager;
import net.sacredlabyrinth.phaed.simpleclans.tasks.CollectFeeTask;
import net.sacredlabyrinth.phaed.simpleclans.tasks.SaveDataTask;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the EVENTS runtime composition plan without starting a Bukkit server.
 */
public class EventsRuntimeBootstrapTest {

    @Test
    public void eventsStartupPathIsIsolatedFromFull() {
        assertEquals(EventsRuntimeComposition.StartupPath.EVENTS,
                EventsRuntimeComposition.resolveStartupPath(ClanRuntime.EVENTS));
        assertEquals(EventsRuntimeComposition.StartupPath.LEAGUE_ONLY,
                EventsRuntimeComposition.resolveStartupPath(ClanRuntime.LEAGUE_ONLY));
        assertEquals(EventsRuntimeComposition.StartupPath.FULL,
                EventsRuntimeComposition.resolveStartupPath(ClanRuntime.FULL));
    }

    @Test
    public void eventsPlanExcludesNormalClanSubsystems() {
        EventsRuntimeComposition plan = EventsRuntimeComposition.planned();

        assertFalse(plan.includes(StorageManager.class));
        assertFalse(plan.includes(ClanBankService.class));
        assertFalse(plan.includes(RequestManager.class));
        assertFalse(plan.includes(ProtectionManager.class));
        assertFalse(plan.includes(SaveDataTask.class));
        assertFalse(plan.includes(CollectFeeTask.class));
        assertFalse(plan.includesComponent(EventsRuntimeComposition.Component.PROXY_CLAN_SYNC));
        assertFalse(plan.includesComponent(EventsRuntimeComposition.Component.DISCORD));
        assertFalse(plan.includesComponent(EventsRuntimeComposition.Component.NORMAL_TASKS));
    }

    @Test
    public void eventsPlanIncludesActiveClanAndLocalChat() {
        EventsRuntimeComposition plan = EventsRuntimeComposition.planned();

        assertTrue(plan.includesComponent(EventsRuntimeComposition.Component.REMOTE_DIRECTORY));
        assertTrue(plan.includesComponent(EventsRuntimeComposition.Component.SELECTION_STORE));
        assertTrue(plan.includesComponent(EventsRuntimeComposition.Component.MIRROR_CLAN_MANAGER));
        assertTrue(plan.includesComponent(EventsRuntimeComposition.Component.ACTIVE_CLAN_SERVICE));
        assertTrue(plan.includesComponent(EventsRuntimeComposition.Component.LOCAL_CHAT));
        assertTrue(plan.includesComponent(EventsRuntimeComposition.Component.LEAGUE_MODULE));
        assertTrue(plan.includesComponent(EventsRuntimeComposition.Component.MENUS));
        assertTrue(plan.includesComponent(EventsRuntimeComposition.Component.LEAGUE_REDIS));
        assertTrue(plan.includesComponent(EventsRuntimeComposition.Component.BUKKIT_PERMISSIONS));
    }

    @Test
    public void activeClanFailureNeverEscalatesToFullRuntime() {
        assertFalse(EventsRuntimeComposition.escalatesToFullOnActiveClanFailure());
    }
}

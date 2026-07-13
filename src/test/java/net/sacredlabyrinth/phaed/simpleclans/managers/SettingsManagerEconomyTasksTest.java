package net.sacredlabyrinth.phaed.simpleclans.managers;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsManagerEconomyTasksTest {

    @Test
    void syncDisabledAlwaysRunsEconomyCollectionTasks() {
        assertTrue(SettingsManager.resolveEconomyCollectionTasks(false, false));
        assertTrue(SettingsManager.resolveEconomyCollectionTasks(false, true));
    }

    @Test
    void syncEnabledRespectsCollectEconomyTasksFlag() {
        assertFalse(SettingsManager.resolveEconomyCollectionTasks(true, false));
        assertTrue(SettingsManager.resolveEconomyCollectionTasks(true, true));
    }
}

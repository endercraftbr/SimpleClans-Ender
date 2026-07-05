package net.sacredlabyrinth.phaed.simpleclans.managers;

import net.sacredlabyrinth.phaed.simpleclans.proxy.SyncMethod;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

public class SyncSettingsManagerTest {

    @Test
    public void redisMethodMapsToRedis() throws IOException {
        SyncSettingsManager manager = manager("sync:\n  method: redis\n");

        assertEquals(SyncMethod.REDIS, manager.getMethod());
    }

    @Test
    public void unknownMethodMapsToNoneAndWarns() throws IOException {
        SyncSettingsManager manager = manager("sync:\n  method: strange\n");

        assertEquals(SyncMethod.NONE, manager.getMethod());
        assertFalse(manager.validate(true).isEmpty());
    }

    @Test
    public void redisWithEmptyUriWarns() throws IOException {
        SyncSettingsManager manager = manager("sync:\n  method: redis\n  redis:\n    uri: ''\n");

        assertFalse(manager.validate(true).isEmpty());
    }

    @Test
    public void multiInstanceWithoutMysqlWarnsWhenRequired() throws IOException {
        SyncSettingsManager manager = manager("sync:\n  method: bungeecord\n  require-mysql: true\n");

        assertFalse(manager.validate(false).isEmpty());
    }

    @Test
    public void emptyServerIdWarnsWhenMultiInstance() throws IOException {
        SyncSettingsManager manager = manager("sync:\n  method: bungeecord\ninstance:\n  server-id: ''\n");

        assertFalse(manager.validate(true).isEmpty());
    }

    @Test
    public void readsEconomyGroupId() throws IOException {
        SyncSettingsManager manager = manager("economy:\n  group-id: oneblock\ninstance:\n  server-id: survival\n");

        assertEquals("oneblock", manager.getEconomyGroupId());
    }

    @Test
    public void readsEconomyMaster() throws IOException {
        SyncSettingsManager manager = manager("economy:\n  master: true\n");

        assertTrue(manager.isEconomyMaster());
    }

    @Test
    public void emptyEconomyGroupIdFallsBackToServerId() throws IOException {
        SyncSettingsManager manager = manager("economy:\n  group-id: ''\ninstance:\n  server-id: survival\n");

        assertEquals("survival", manager.getEconomyGroupId());
    }

    @Test
    public void economyMasterWithoutMysqlWarnsWhenMultiInstance() throws IOException {
        SyncSettingsManager manager = manager("sync:\n  method: redis\n  redis:\n    uri: redis://localhost\n"
                + "economy:\n  master: true\n");

        assertFalse(manager.validate(false).isEmpty());
    }

    @Test
    public void redisWithoutDiscordChatWarns() throws IOException {
        SettingsManager settings = org.mockito.Mockito.mock(SettingsManager.class);
        org.mockito.Mockito.when(settings.is(SettingsManager.ConfigField.DISCORDCHAT_ENABLE)).thenReturn(false);

        SyncSettingsManager manager = manager("sync:\n  method: redis\n  redis:\n    uri: redis://localhost\n");
        List<String> warnings = manager.validate(settings);

        assertTrue(warnings.stream().anyMatch(w -> w.contains("discordchat.enable=false")));
    }

    private SyncSettingsManager manager(String yaml) throws IOException {
        File file = Files.createTempFile("simpleclans-sync", ".yml").toFile();
        Files.write(file.toPath(), yaml.getBytes("UTF-8"));
        return new SyncSettingsManager(file);
    }
}

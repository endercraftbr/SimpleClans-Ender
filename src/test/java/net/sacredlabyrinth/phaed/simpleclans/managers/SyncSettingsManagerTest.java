package net.sacredlabyrinth.phaed.simpleclans.managers;

import net.sacredlabyrinth.phaed.simpleclans.proxy.SyncMethod;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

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

    private SyncSettingsManager manager(String yaml) throws IOException {
        File file = Files.createTempFile("simpleclans-sync", ".yml").toFile();
        Files.write(file.toPath(), yaml.getBytes("UTF-8"));
        return new SyncSettingsManager(file);
    }
}

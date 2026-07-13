package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class MenuManagerTest {

    private SimpleClans previousInstance;

    @BeforeEach
    void setUp() throws Exception {
        previousInstance = SimpleClans.getInstance();
        SimpleClans plugin = mock(SimpleClans.class);
        when(plugin.getLogger()).thenReturn(Logger.getLogger("MenuManagerTest"));
        when(plugin.getSettingsManager()).thenReturn(mock(SettingsManager.class));
        when(plugin.getClanManager()).thenReturn(mock(ClanManager.class));
        when(plugin.getResource(org.mockito.ArgumentMatchers.anyString())).thenAnswer(invocation ->
                SimpleClans.class.getClassLoader().getResourceAsStream(invocation.getArgument(0)));
        setInstance(plugin);
    }

    @AfterEach
    void tearDown() throws Exception {
        setInstance(previousInstance);
    }

    @Test
    void reloadRestoresMissingMenusFromJar(@TempDir Path tempDir) {
        File menusFolder = tempDir.resolve("menus").toFile();
        MenuManager manager = new MenuManager(SimpleClans.getInstance(), menusFolder);
        manager.reload();

        assertTrue(new File(menusFolder, "main.yml").exists(), "main.yml should be copied from JAR");
        assertTrue(new File(menusFolder, "no-clan.yml").exists(), "no-clan.yml should be copied from JAR");
        assertNotNull(manager.getMenu("main"));
        assertNotNull(manager.getMenu("no-clan"));
    }

    private static void setInstance(SimpleClans instance) throws Exception {
        Field field = SimpleClans.class.getDeclaredField("instance");
        field.setAccessible(true);
        field.set(null, instance);
    }
}

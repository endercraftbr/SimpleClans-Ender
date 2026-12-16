package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitScheduler;
import org.bukkit.scheduler.BukkitTask;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BukkitMainThreadExecutorTest {

    private MockedStatic<Bukkit> bukkitStatic;
    private Plugin plugin;
    private BukkitScheduler scheduler;

    @BeforeEach
    void setUp() {
        plugin = mock(Plugin.class);
        scheduler = mock(BukkitScheduler.class);
        Server server = mock(Server.class);
        when(server.getScheduler()).thenReturn(scheduler);
        when(scheduler.runTask(eq(plugin), any(Runnable.class))).thenReturn(mock(BukkitTask.class));

        bukkitStatic = Mockito.mockStatic(Bukkit.class);
        bukkitStatic.when(Bukkit::getScheduler).thenReturn(scheduler);
        bukkitStatic.when(Bukkit::getServer).thenReturn(server);
    }

    @AfterEach
    void tearDown() {
        bukkitStatic.close();
    }

    @Test
    void executeDelegatesToBukkitSchedulerRunTask() {
        BukkitMainThreadExecutor executor = new BukkitMainThreadExecutor(plugin);
        AtomicBoolean ran = new AtomicBoolean(false);
        Runnable task = () -> ran.set(true);

        when(scheduler.runTask(eq(plugin), any(Runnable.class))).thenAnswer(invocation -> {
            Runnable scheduled = invocation.getArgument(1);
            scheduled.run();
            return mock(BukkitTask.class);
        });

        executor.execute(task);

        verify(scheduler).runTask(eq(plugin), any(Runnable.class));
        assertTrue(ran.get());
    }
}

package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MainThreadReentrancyTest {

    @Test
    void pumpRunsTasksEnqueuedWhileWaiting() throws Exception {
        CompletableFuture<String> future = new CompletableFuture<>();
        AtomicBoolean ran = new AtomicBoolean(false);

        Thread waiter = new Thread(() -> {
            Thread enqueuer = new Thread(() -> {
                while (!MainThreadReentrancy.hasActivePump()) {
                    Thread.yield();
                }
                MainThreadReentrancy.enqueue(() -> {
                    ran.set(true);
                    future.complete("ok");
                });
            }, "enqueuer");
            enqueuer.start();
            try {
                assertEquals("ok", MainThreadReentrancy.await(future, 2, TimeUnit.SECONDS));
            } catch (Exception ex) {
                throw new AssertionError(ex);
            }
        }, "fake-main");
        waiter.start();
        waiter.join(3_000L);
        assertTrue(ran.get());
    }
}

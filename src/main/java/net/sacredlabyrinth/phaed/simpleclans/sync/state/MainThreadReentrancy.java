package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Allows the Bukkit main thread to wait for async work while still processing
 * tasks that would otherwise be scheduled back onto the main thread.
 */
public final class MainThreadReentrancy {

    private static final AtomicReference<PumpSession> ACTIVE = new AtomicReference<>();

    private MainThreadReentrancy() {
    }

    public static boolean isPumping() {
        PumpSession session = ACTIVE.get();
        return session != null && session.waiterThread == Thread.currentThread();
    }

    public static boolean hasActivePump() {
        return ACTIVE.get() != null;
    }

    public static void enqueue(Runnable task) {
        PumpSession session = ACTIVE.get();
        if (session == null) {
            throw new IllegalStateException("no main-thread pump active");
        }
        session.pending.offer(task);
    }

    public static <T> T await(CompletableFuture<T> future, long timeout, TimeUnit unit)
            throws ExecutionException, InterruptedException, TimeoutException {
        PumpSession session = new PumpSession(Thread.currentThread());
        if (!ACTIVE.compareAndSet(null, session)) {
            throw new IllegalStateException("nested main-thread pump not supported");
        }
        long deadlineNanos = System.nanoTime() + unit.toNanos(timeout);
        try {
            while (!future.isDone()) {
                Runnable task = session.pending.poll();
                if (task != null) {
                    task.run();
                    continue;
                }
                long remainingMillis = TimeUnit.NANOSECONDS.toMillis(deadlineNanos - System.nanoTime());
                if (remainingMillis <= 0L) {
                    throw new TimeoutException();
                }
                Thread.sleep(Math.min(remainingMillis, 2L));
            }
            return future.get();
        } finally {
            ACTIVE.compareAndSet(session, null);
        }
    }

    private static final class PumpSession {
        private final Thread waiterThread;
        private final Queue<Runnable> pending = new ConcurrentLinkedQueue<>();

        private PumpSession(Thread waiterThread) {
            this.waiterThread = waiterThread;
        }
    }
}

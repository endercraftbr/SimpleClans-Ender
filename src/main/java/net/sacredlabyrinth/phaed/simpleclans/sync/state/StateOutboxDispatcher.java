package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.OutboxRecord;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

public final class StateOutboxDispatcher implements AutoCloseable {

    private final OutboxSource outboxSource;
    private final ClanStateTransport transport;
    private final int batchSize;
    private final long pollIntervalMillis;
    private final ExecutorService publishExecutor;
    private final ScheduledExecutorService scheduler;
    private final AtomicBoolean running = new AtomicBoolean();

    public StateOutboxDispatcher(
            OutboxSource outboxSource,
            ClanStateTransport transport,
            int batchSize,
            long pollIntervalMillis) {
        this.outboxSource = outboxSource;
        this.transport = transport;
        this.batchSize = batchSize;
        this.pollIntervalMillis = pollIntervalMillis;
        this.publishExecutor = Executors.newSingleThreadExecutor(r -> {
            Thread thread = new Thread(r, "state-outbox-dispatcher");
            thread.setDaemon(true);
            return thread;
        });
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread thread = new Thread(r, "state-outbox-scheduler");
            thread.setDaemon(true);
            return thread;
        });
    }

    public void start() {
        if (!running.compareAndSet(false, true)) {
            return;
        }
        scheduler.scheduleWithFixedDelay(this::pollSafely, 0L, pollIntervalMillis, TimeUnit.MILLISECONDS);
    }

    public void pollOnce() throws Exception {
        List<OutboxRecord> unpublished = outboxSource.findUnpublished(batchSize);
        for (OutboxRecord record : unpublished) {
            publishRecord(record);
        }
    }

    private void pollSafely() {
        if (!running.get()) {
            return;
        }
        publishExecutor.execute(() -> {
            try {
                pollOnce();
            } catch (Exception ex) {
                // next poll retries unpublished rows
            }
        });
    }

    private void publishRecord(OutboxRecord record) throws Exception {
        StateEvent event = record.toStateEvent();
        try {
            String streamId = transport.publish(event).join();
            outboxSource.markPublished(record.getEventId(), streamId);
        } catch (Exception ex) {
            outboxSource.markPublishFailure(record.getEventId(), ex.getMessage());
            throw ex;
        }
    }

    @Override
    public void close() {
        running.set(false);
        scheduler.shutdownNow();
        publishExecutor.shutdownNow();
    }
}

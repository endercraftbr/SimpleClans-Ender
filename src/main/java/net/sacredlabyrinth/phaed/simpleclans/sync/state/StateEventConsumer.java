package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;
import net.sacredlabyrinth.phaed.simpleclans.state.StateEventType;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;

public final class StateEventConsumer implements StateEventHandler, AutoCloseable {

    @FunctionalInterface
    public interface EventApplier {
        void apply(StateEvent event) throws Exception;
    }

    private final String groupId;
    private final String serverId;
    private final ClanStateTransport transport;
    private final ClanStateReadinessGate readinessGate;
    private final EventApplier applier;
    private final Executor applyExecutor;
    private final Function<StateAggregate, CompletableFuture<Long>> snapshotLoader;

    public StateEventConsumer(
            String groupId,
            String serverId,
            ClanStateTransport transport,
            ClanStateReadinessGate readinessGate,
            EventApplier applier,
            Executor applyExecutor,
            Function<StateAggregate, CompletableFuture<Long>> snapshotLoader) {
        this.groupId = groupId;
        this.serverId = serverId;
        this.transport = transport;
        this.readinessGate = readinessGate;
        this.applier = applier;
        this.applyExecutor = applyExecutor;
        this.snapshotLoader = snapshotLoader;
    }

    public void start() {
        transport.start(this);
    }

    @Override
    public void onEvent(StateEvent event) {
        if (!groupId.equals(event.getGroupId())) {
            return;
        }
        if (event.getType() == StateEventType.FENCE || event.getType() == StateEventType.RELEASE) {
            handleEvent(event);
            return;
        }
        applyExecutor.execute(() -> handleEvent(event));
    }

    private void handleEvent(StateEvent event) {
        try {
            StateAggregate aggregate = event.getAggregate();
            switch (event.getType()) {
                case FENCE:
                    readinessGate.onFence(aggregate, event.getStateVersion());
                    transport.acknowledge(event.getEventId(), serverId, event.getStateVersion()).join();
                    break;
                case SNAPSHOT:
                    long currentVersion = readinessGate.appliedVersion(aggregate);
                    if (event.getStateVersion() <= currentVersion) {
                        transport.acknowledge(event.getEventId(), serverId, event.getStateVersion()).join();
                        return;
                    }
                    if (event.getStateVersion() > currentVersion + 1) {
                        readinessGate.markRecovering(aggregate);
                        Long reloadedVersion = snapshotLoader.apply(aggregate).join();
                        if (reloadedVersion == null || reloadedVersion < event.getStateVersion() - 1) {
                            return;
                        }
                    }
                    applier.apply(event);
                    readinessGate.onSnapshotApplied(aggregate, event.getStateVersion());
                    transport.acknowledge(event.getEventId(), serverId, event.getStateVersion()).join();
                    break;
                case DELETE:
                    applier.apply(event);
                    readinessGate.onSnapshotApplied(aggregate, event.getStateVersion());
                    transport.acknowledge(event.getEventId(), serverId, event.getStateVersion()).join();
                    break;
                case RELEASE:
                    if (readinessGate.onRelease(aggregate, event.getStateVersion())) {
                        transport.acknowledge(event.getEventId(), serverId, event.getStateVersion()).join();
                    }
                    break;
                default:
                    break;
            }
        } catch (Exception ex) {
            readinessGate.markRecovering(event.getAggregate());
        }
    }

    @Override
    public void close() {
        // transport lifecycle owned by caller
    }
}

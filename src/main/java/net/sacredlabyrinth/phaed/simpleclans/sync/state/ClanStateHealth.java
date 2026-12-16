package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.sync.state.ClanStateRuntime.BootstrapPhase;
import net.sacredlabyrinth.phaed.simpleclans.sync.state.ClanStateReadinessGate.ReadinessStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class ClanStateHealth {

    private final BootstrapPhase phase;
    private final String serverId;
    private final String groupId;
    private final int schemaVersion;
    private final String role;
    private final String buildFingerprint;
    private final boolean distributed;
    private final int pendingOutbox;
    private final Map<String, Long> aggregateStatuses;
    private final @Nullable String lastError;

    private ClanStateHealth(
            BootstrapPhase phase,
            String serverId,
            String groupId,
            int schemaVersion,
            String role,
            String buildFingerprint,
            boolean distributed,
            int pendingOutbox,
            Map<String, Long> aggregateStatuses,
            @Nullable String lastError) {
        this.phase = phase;
        this.serverId = serverId;
        this.groupId = groupId;
        this.schemaVersion = schemaVersion;
        this.role = role;
        this.buildFingerprint = buildFingerprint;
        this.distributed = distributed;
        this.pendingOutbox = pendingOutbox;
        this.aggregateStatuses = aggregateStatuses;
        this.lastError = lastError;
    }

    public static ClanStateHealth capture(@NotNull ClanStateRuntime runtime) {
        Objects.requireNonNull(runtime, "runtime");
        Map<String, Long> statuses = new LinkedHashMap<>();
        ClanStateReadinessGate gate = runtime.getReadinessGate();
        for (Map.Entry<StateAggregate, ReadinessStatus> entry : snapshotGateStatuses(gate).entrySet()) {
            if (entry.getValue() != ReadinessStatus.READY) {
                statuses.put(entry.getKey().toString(), gate.appliedVersion(entry.getKey()));
            }
        }
        int pending = 0;
        try {
            pending = runtime.getOutboxSource().findUnpublished(1_000).size();
        } catch (Exception ignored) {
            // health snapshot is best effort
        }
        return new ClanStateHealth(
                runtime.getPhase(),
                runtime.getServerId(),
                runtime.getGroupId(),
                runtime.getSchemaVersion(),
                runtime.getRole().name(),
                runtime.getBuildFingerprint(),
                runtime.isDistributed(),
                pending,
                Collections.unmodifiableMap(statuses),
                runtime.getLastError());
    }

    public BootstrapPhase getPhase() {
        return phase;
    }

    public String getServerId() {
        return serverId;
    }

    public String getGroupId() {
        return groupId;
    }

    public int getSchemaVersion() {
        return schemaVersion;
    }

    public String getRole() {
        return role;
    }

    public String getBuildFingerprint() {
        return buildFingerprint;
    }

    public boolean isDistributed() {
        return distributed;
    }

    public int getPendingOutbox() {
        return pendingOutbox;
    }

    public Map<String, Long> getAggregateStatuses() {
        return aggregateStatuses;
    }

    public @Nullable String getLastError() {
        return lastError;
    }

    public List<String> formatLines() {
        List<String> lines = new ArrayList<>();
        lines.add("phase=" + phase);
        lines.add("server=" + serverId);
        lines.add("group=" + groupId);
        lines.add("role=" + role);
        lines.add("schema=" + schemaVersion);
        lines.add("build=" + buildFingerprint);
        lines.add("distributed=" + distributed);
        lines.add("outbox.pending=" + pendingOutbox);
        if (lastError != null) {
            lines.add("lastError=" + lastError);
        }
        for (Map.Entry<String, Long> entry : aggregateStatuses.entrySet()) {
            lines.add("aggregate." + entry.getKey() + ".appliedVersion=" + entry.getValue());
        }
        return lines;
    }

    private static Map<StateAggregate, ReadinessStatus> snapshotGateStatuses(ClanStateReadinessGate gate) {
        return gate.snapshotStatuses();
    }
}

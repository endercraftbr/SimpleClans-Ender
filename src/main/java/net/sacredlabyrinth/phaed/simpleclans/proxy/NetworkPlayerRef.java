package net.sacredlabyrinth.phaed.simpleclans.proxy;

import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

public final class NetworkPlayerRef {

    private final UUID uuid;
    private final String name;
    private final String serverId;

    public NetworkPlayerRef(@NotNull UUID uuid, @NotNull String name, @NotNull String serverId) {
        this.uuid = uuid;
        this.name = name;
        this.serverId = serverId;
    }

    public @NotNull UUID getUuid() {
        return uuid;
    }

    public @NotNull String getName() {
        return name;
    }

    public @NotNull String getServerId() {
        return serverId;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof NetworkPlayerRef)) {
            return false;
        }
        NetworkPlayerRef that = (NetworkPlayerRef) other;
        return uuid.equals(that.uuid) && name.equals(that.name) && serverId.equals(that.serverId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(uuid, name, serverId);
    }
}

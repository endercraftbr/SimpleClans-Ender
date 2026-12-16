package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;
import java.util.UUID;

/**
 * A player's persisted active clan choice on the events runtime: which {@link LeagueClanRef}
 * they picked and when. Immutable value object mirrored to/from {@code active-clans.db} by
 * {@link ActiveClanSelectionStore}.
 */
public final class ActiveClanSelection {

    private final UUID playerUuid;
    private final LeagueClanRef clanRef;
    private final long selectedAt;

    public ActiveClanSelection(@NotNull UUID playerUuid, @NotNull LeagueClanRef clanRef, long selectedAt) {
        this.playerUuid = Objects.requireNonNull(playerUuid, "playerUuid is required");
        this.clanRef = Objects.requireNonNull(clanRef, "clanRef is required");
        this.selectedAt = selectedAt;
    }

    public UUID getPlayerUuid() {
        return playerUuid;
    }

    public LeagueClanRef getClanRef() {
        return clanRef;
    }

    public long getSelectedAt() {
        return selectedAt;
    }
}

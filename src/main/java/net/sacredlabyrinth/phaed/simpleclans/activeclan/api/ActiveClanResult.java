package net.sacredlabyrinth.phaed.simpleclans.activeclan.api;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;

/**
 * Terminal result of {@link ActiveClanService#ensureActiveClan} /
 * {@link ActiveClanService#openSelectionMenu}.
 */
public final class ActiveClanResult {

    private final ActiveClanStatus status;
    private final @Nullable LeagueClanRef clanRef;

    private ActiveClanResult(@NotNull ActiveClanStatus status, @Nullable LeagueClanRef clanRef) {
        this.status = Objects.requireNonNull(status, "status");
        this.clanRef = clanRef;
    }

    public static ActiveClanResult of(@NotNull ActiveClanStatus status) {
        return new ActiveClanResult(status, null);
    }

    public static ActiveClanResult ready(@NotNull LeagueClanRef clanRef) {
        return new ActiveClanResult(ActiveClanStatus.READY, Objects.requireNonNull(clanRef, "clanRef"));
    }

    public ActiveClanStatus getStatus() {
        return status;
    }

    public Optional<LeagueClanRef> getClanRef() {
        return Optional.ofNullable(clanRef);
    }
}

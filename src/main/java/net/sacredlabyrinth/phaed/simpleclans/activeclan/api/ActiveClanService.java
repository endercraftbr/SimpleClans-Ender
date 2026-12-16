package net.sacredlabyrinth.phaed.simpleclans.activeclan.api;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

/**
 * Resolves and materializes the player's active clan on the {@code events} runtime.
 */
public interface ActiveClanService {

    /**
     * Synchronous lookup of the currently materialized active clan. Never schedules I/O.
     */
    Optional<LeagueClanRef> getActiveClan(@NotNull UUID playerUuid);

    /**
     * Ensures the player has a resolved active clan, restoring a persisted choice or discovering
     * memberships. Concurrent calls for the same UUID share one pending operation. When a menu is
     * required the returned stage stays pending until a terminal status.
     */
    CompletionStage<ActiveClanResult> ensureActiveClan(@NotNull Player player);

    /**
     * Forces the selection-menu path (used by {@code /clan-selecionar}). Still returns
     * {@link ActiveClanStatus#DENIED} outside selection worlds.
     */
    CompletionStage<ActiveClanResult> openSelectionMenu(@NotNull Player player);

    /**
     * Whether the player is currently in a world that allows changing the active clan selection.
     */
    boolean canChangeSelection(@NotNull Player player);

    /**
     * Invalidates any in-flight resolution/menu for the player (quit/generation bump).
     * Does not detach mirrors or touch SQLite — callers handle detach separately.
     */
    void cancelPending(@NotNull UUID playerUuid);
}

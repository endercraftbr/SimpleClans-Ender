package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.LongConsumer;

/**
 * Internal port that opens the active-clan selection inventory. Does not expose a public
 * {@code MENU_OPENED} status — the caller's {@link java.util.concurrent.CompletionStage} stays
 * pending until {@code onSelect} or {@code onCancel} fires for the given generation.
 */
public interface ActiveClanSelectionPresenter {

    void open(@NotNull Player player,
              long generation,
              @NotNull List<LeagueClanRef> memberships,
              @NotNull BiConsumer<Long, LeagueClanRef> onSelect,
              @NotNull LongConsumer onCancel);
}

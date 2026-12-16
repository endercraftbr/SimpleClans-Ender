package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueGroupRegistry;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.frames.ActiveClanSelectionFrame;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.LongConsumer;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

/**
 * Opens {@link ActiveClanSelectionFrame} for the active-clan selection flow.
 */
public final class ActiveClanSelectionFramePresenter implements ActiveClanSelectionPresenter {

    private final LeagueGroupRegistry groupRegistry;

    public ActiveClanSelectionFramePresenter(@NotNull LeagueGroupRegistry groupRegistry) {
        this.groupRegistry = Objects.requireNonNull(groupRegistry, "groupRegistry");
    }

    @Override
    public void open(@NotNull Player player,
                     long generation,
                     @NotNull List<LeagueClanRef> memberships,
                     @NotNull BiConsumer<Long, LeagueClanRef> onSelect,
                     @NotNull LongConsumer onCancel) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(memberships, "memberships");
        Objects.requireNonNull(onSelect, "onSelect");
        Objects.requireNonNull(onCancel, "onCancel");

        String title = resolveTitle(player);
        ActiveClanSelectionFrame frame = new ActiveClanSelectionFrame(
                player,
                generation,
                memberships,
                groupId -> groupRegistry.findDisplayName(groupId).orElse(groupId),
                onSelect,
                onCancel,
                title);
        InventoryDrawer.open(frame);
    }

    private @Nullable String resolveTitle(Player player) {
        try {
            return lang("active.clan.menu.title", player);
        } catch (RuntimeException ignored) {
            return null;
        }
    }
}

package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import net.sacredlabyrinth.phaed.simpleclans.ui.CloseAwareFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponentImpl;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.LongConsumer;

/**
 * Selection inventory for active clans. Does not query databases or decide validity —
 * it only forwards the chosen {@link LeagueClanRef} and generation to the service.
 */
public final class ActiveClanSelectionFrame extends SCFrame implements CloseAwareFrame {

    private final long generation;
    private final List<LeagueClanRef> memberships;
    private final Function<String, String> groupDisplayName;
    private final BiConsumer<Long, LeagueClanRef> onSelect;
    private final LongConsumer onCancel;
    private final String title;
    private boolean selectionSubmitted;

    public ActiveClanSelectionFrame(@NotNull Player viewer,
                                    long generation,
                                    @NotNull List<LeagueClanRef> memberships,
                                    @NotNull Function<String, String> groupDisplayName,
                                    @NotNull BiConsumer<Long, LeagueClanRef> onSelect,
                                    @NotNull LongConsumer onCancel,
                                    @Nullable String title) {
        super(null, viewer);
        this.generation = generation;
        this.memberships = List.copyOf(Objects.requireNonNull(memberships, "memberships"));
        this.groupDisplayName = Objects.requireNonNull(groupDisplayName, "groupDisplayName");
        this.onSelect = Objects.requireNonNull(onSelect, "onSelect");
        this.onCancel = Objects.requireNonNull(onCancel, "onCancel");
        this.title = title == null || title.isEmpty()
                ? ChatColor.DARK_PURPLE + "Select Active Clan"
                : title;
    }

    @Override
    public @NotNull String getTitle() {
        return title;
    }

    @Override
    public int getSize() {
        int rows = Math.max(1, (memberships.size() + 8) / 9);
        return Math.min(54, rows * 9);
    }

    @Override
    public void createComponents() {
        for (int i = 0; i < memberships.size() && i < getSize(); i++) {
            LeagueClanRef ref = memberships.get(i);
            String groupName = groupDisplayName.apply(ref.getGroupId());
            String displayName = ChatColor.AQUA + "[" + ref.getClanTagSnapshot() + "] "
                    + ChatColor.WHITE + ref.getClanNameSnapshot();
            List<String> lore = Arrays.asList(
                    ChatColor.GRAY + groupName,
                    ChatColor.DARK_GRAY + ref.getGroupId() + ":" + ref.getClanId());
            SCComponent component = new SCComponentImpl(displayName, lore, Material.NAME_TAG, i);
            component.setListener(ClickType.LEFT, () -> submitSelection(ref));
            add(component);
        }
    }

    /**
     * Marks the selection before inventory close so {@link #onClose()} does not cancel.
     */
    public void submitSelection(@NotNull LeagueClanRef ref) {
        if (selectionSubmitted) {
            return;
        }
        selectionSubmitted = true;
        onSelect.accept(generation, Objects.requireNonNull(ref, "ref"));
    }

    public boolean isSelectionSubmitted() {
        return selectionSubmitted;
    }

    public long getGeneration() {
        return generation;
    }

    @Override
    public void onClose() {
        if (!selectionSubmitted) {
            onCancel.accept(generation);
        }
    }
}

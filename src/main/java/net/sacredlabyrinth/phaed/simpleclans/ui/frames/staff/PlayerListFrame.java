package net.sacredlabyrinth.phaed.simpleclans.ui.frames.staff;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.frames.Components;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

public class PlayerListFrame extends SCFrame {

    private final boolean onlineOnly;
    private Paginator paginator;
    private List<OfflinePlayer> players;

    public PlayerListFrame(@NotNull Player viewer, @Nullable SCFrame parent, boolean onlineOnly) {
        super(parent, viewer);
        this.onlineOnly = onlineOnly;
        loadPlayers();
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
			int slot = Components.getListSlot(paginator, i);
            OfflinePlayer player = players.get(i);
            SCComponent c = Components.getPlayerComponent(this, getViewer(), player, slot, false);
            c.setListener(ClickType.LEFT, () -> InventoryDrawer.open(new PlayerDetailsFrame(getViewer(), this, player)));

            add(c);
        }
    }

    private void loadPlayers() {
        if (onlineOnly) {
            players = new ArrayList<>(Bukkit.getOnlinePlayers());
        } else {
            players = Stream.concat(
                            SimpleClans.getInstance().getClanManager().getAllClanPlayers().stream().
                                    map(cp -> Bukkit.getOfflinePlayer(cp.getUniqueId())),
                            Bukkit.getOnlinePlayers().stream())
                    .distinct().collect(Collectors.toList());
        }
        players = players.stream().filter(p -> p.getName() != null).collect(Collectors.toList());
        players.sort(Comparator.comparing(OfflinePlayer::getName));
        paginator = new Paginator(Components.LIST_PAGE_SIZE, players.size());
    }

    private void previousPage() {
        if (paginator.previousPage()) {
            updateFrame();
        }
    }

    private void nextPage() {
        if (paginator.nextPage()) {
            updateFrame();
        }
    }

    private void updateFrame() {
        InventoryDrawer.open(this);
    }

    @Override
    public @NotNull String getTitle() {
        return lang("gui.player.list.title", getViewer());
    }

    @Override
    public int getSize() {
		return Components.LIST_FRAME_SIZE;
	}

}

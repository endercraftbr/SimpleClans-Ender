package net.sacredlabyrinth.phaed.simpleclans.ui.frames.staff;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.frames.Components;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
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

public class PlayerListFrame extends HybridMenuFrame {

    private final Paginator paginator;
    private final List<OfflinePlayer> players;

    public PlayerListFrame(@NotNull Player viewer, @Nullable SCFrame parent, boolean onlineOnly) {
        super(parent, viewer, "staff-player-list", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        List<OfflinePlayer> loaded;
        if (onlineOnly) {
            loaded = new ArrayList<>(Bukkit.getOnlinePlayers());
        } else {
            loaded = Stream.concat(
                            SimpleClans.getInstance().getClanManager().getAllClanPlayers().stream()
                                    .map(cp -> Bukkit.getOfflinePlayer(cp.getUniqueId())),
                            Bukkit.getOnlinePlayers().stream())
                    .distinct().collect(Collectors.toList());
        }
        players = loaded.stream().filter(p -> p.getName() != null)
                .sorted(Comparator.comparing(OfflinePlayer::getName)).collect(Collectors.toList());
        paginator = new Paginator(Components.LIST_PAGE_SIZE, players.size());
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

    private void previousPage() {
        if (paginator.previousPage()) {
            InventoryDrawer.open(this);
        }
    }

    private void nextPage() {
        if (paginator.nextPage()) {
            InventoryDrawer.open(this);
        }
    }
}

package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuContext;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import net.sacredlabyrinth.phaed.simpleclans.utils.VanishUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.util.List;
import java.util.Objects;

public class CoordsFrame extends HybridMenuFrame {

    private final List<ClanPlayer> allMembers;
    private final Paginator paginator;

    public CoordsFrame(Player viewer, SCFrame parent, Clan subject) {
        super(parent, viewer, "coords", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        context.setClan(subject);
        allMembers = VanishUtils.getNonVanished(getViewer(), subject);
        allMembers.sort((cp1, cp2) -> Boolean.compare(cp1.isLeader(), cp2.isLeader()));
        paginator = new Paginator(Components.LIST_PAGE_SIZE, allMembers);
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            int slot = Components.getListSlot(paginator, i);
            ClanPlayer cp = allMembers.get(i);
            Location cpLoc = Objects.requireNonNull(cp.toPlayer()).getLocation();
            int distance = (int) Math.ceil(cpLoc.toVector().distance(getViewer().getLocation().toVector()));
            OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(cp.getUniqueId());

            MenuContext entryContext = context.copy();
            entryContext.setTargetPlayer(offlinePlayer);
            entryContext.setTargetClanPlayer(cp);
            entryContext.putPlaceholder("player_name", cp.getName());
            entryContext.putPlaceholder("distance", String.valueOf(distance));
            entryContext.putPlaceholder("x", String.valueOf(cpLoc.getBlockX()));
            entryContext.putPlaceholder("y", String.valueOf(cpLoc.getBlockY()));
            entryContext.putPlaceholder("z", String.valueOf(cpLoc.getBlockZ()));
            entryContext.putPlaceholder("world", Objects.requireNonNull(cpLoc.getWorld()).getName());

            SCComponent component = menuManager.getComponentFactory()
                    .buildTemplate(menu(), "player_entry", slot, this, getViewer(), entryContext);
            if (component == null) {
                continue;
            }
            component.setListener(ClickType.LEFT,
                    () -> InventoryDrawer.open(new PlayerDetailsFrame(getViewer(), this, offlinePlayer)));
            add(component);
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

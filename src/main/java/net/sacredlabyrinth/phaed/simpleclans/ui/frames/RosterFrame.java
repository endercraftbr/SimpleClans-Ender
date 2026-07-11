package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.frames.staff.PlayerDetailsFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class RosterFrame extends HybridMenuFrame {

    private final Clan subject;
    private final boolean staff;
    private final boolean includeManagementItems;
    private final List<ClanPlayer> allMembers;
    private final Paginator paginator;

    public RosterFrame(Player viewer, SCFrame parent, Clan subject) {
        this(viewer, parent, subject, "roster", true, false);
    }

    public RosterFrame(Player viewer, SCFrame parent, Clan subject, boolean staff) {
        this(viewer, parent, subject, "roster", !staff, staff);
    }

    public RosterFrame(Player viewer, SCFrame parent, Clan subject, @NotNull String menuId,
                       boolean includeManagementItems, boolean staff) {
        super(parent, viewer, menuId, SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        this.subject = subject;
        this.staff = staff;
        this.includeManagementItems = includeManagementItems;
        context.setClan(subject);
        context.putPlaceholder("clan_name", ChatUtils.stripColors(subject.getColorTag()));

        allMembers = subject.getLeaders();
        allMembers.addAll(subject.getNonLeaders());
        paginator = new Paginator(Components.LIST_PAGE_SIZE, allMembers.size());
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
        if (includeManagementItems && !staff) {
            addConfiguredItems();
        }

        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            int slot = Components.getListSlot(paginator, i);
            ClanPlayer cp = allMembers.get(i);
            SCComponent playerComponent = Components.getPlayerComponent(this, getViewer(), cp, slot, !staff);
            if (staff) {
                playerComponent.setListener(ClickType.LEFT, () -> InventoryDrawer.open(
                        new PlayerDetailsFrame(getViewer(), this, Bukkit.getOfflinePlayer(cp.getUniqueId()))));
            }
            add(playerComponent);
        }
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
}

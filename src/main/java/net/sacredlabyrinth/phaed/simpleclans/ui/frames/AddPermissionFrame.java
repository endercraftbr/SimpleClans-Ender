package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.Rank;
import net.sacredlabyrinth.phaed.simpleclans.RankPermission;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.RolesManager;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuContext;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.entity.Player;

import java.util.Arrays;

public class AddPermissionFrame extends HybridMenuFrame {

    private final Rank rank;
    private final Paginator paginator;
    private RankPermission[] permissions;

    public AddPermissionFrame(SCFrame parent, Player viewer, Rank rank) {
        super(parent, viewer, "add-permission", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        this.rank = rank;
        paginator = new Paginator(Components.LIST_PAGE_SIZE, 0);
        context.putPlaceholder("rank_name", rank.getName());
    }

    @Override
    public void createComponents() {
        refreshAvailablePermissions();
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
        RolesManager rolesManager = SimpleClans.getInstance().getRolesManager();
        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            int slot = Components.getListSlot(paginator, i);
            RankPermission permission = permissions[i];
            MenuContext entryContext = context.copy();
            PermissionsFrame.putPermissionPlaceholders(entryContext, rolesManager, permission.toString());
            SCComponent component = menuManager.getComponentFactory()
                    .buildTemplate(menu(), "permission_entry", slot, this, getViewer(), entryContext);
            if (component != null) {
                add(component);
            }
        }
    }

    private void refreshAvailablePermissions() {
        RolesManager rolesManager = SimpleClans.getInstance().getRolesManager();
        permissions = Arrays.stream(RankPermission.values())
                .filter(p -> !rank.getPermissions().contains(p.toString()))
                .sorted(rolesManager.permissionComparator())
                .toArray(RankPermission[]::new);
        paginator.setTotalElements(permissions.length);
        paginator.clampCurrentPage();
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

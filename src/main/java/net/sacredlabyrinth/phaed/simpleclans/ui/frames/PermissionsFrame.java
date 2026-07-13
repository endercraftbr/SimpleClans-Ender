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

import java.util.Comparator;

public class PermissionsFrame extends HybridMenuFrame {

    private final Rank rank;
    private final Paginator paginator;
    private String[] permissions;

    public PermissionsFrame(SCFrame parent, Player viewer, Rank rank) {
        super(parent, viewer, "permissions", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        this.rank = rank;
        paginator = new Paginator(Components.LIST_PAGE_SIZE, 0);
        context.putPlaceholder("rank_name", rank.getName());
    }

    @Override
    public void createComponents() {
        refreshPermissions();
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
        addConfiguredItems();

        RolesManager rolesManager = SimpleClans.getInstance().getRolesManager();
        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            int slot = Components.getListSlot(paginator, i);
            String permission = permissions[i];
            MenuContext entryContext = context.copy();
            putPermissionPlaceholders(entryContext, rolesManager, permission);
            SCComponent component = menuManager.getComponentFactory()
                    .buildTemplate(menu(), "permission_entry", slot, this, getViewer(), entryContext);
            if (component != null) {
                add(component);
            }
        }
    }

    private void refreshPermissions() {
        RolesManager rolesManager = SimpleClans.getInstance().getRolesManager();
        permissions = rank.getPermissions().stream()
                .sorted(Comparator.comparing((String permissionId) -> {
                    RankPermission rankPermission = RankPermission.fromId(permissionId);
                    return rankPermission == null ? Integer.MAX_VALUE
                            : rolesManager.getCategoryOrder(rolesManager.getCategoryId(permissionId));
                }).thenComparing(permissionId -> rolesManager.getDisplayName(permissionId), String.CASE_INSENSITIVE_ORDER)
                        .thenComparing(String::toString))
                .toArray(String[]::new);
        paginator.setTotalElements(permissions.length);
        paginator.clampCurrentPage();
    }

    static void putPermissionPlaceholders(MenuContext context, RolesManager rolesManager, String permissionId) {
        context.putPlaceholder("permission", permissionId);
        context.putPlaceholder("permission_name", rolesManager.getDisplayName(permissionId));
        context.putPlaceholder("permission_category", rolesManager.getCategoryDisplayName(permissionId));
        context.putPlaceholder("permission_material", rolesManager.getMaterialName(permissionId));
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

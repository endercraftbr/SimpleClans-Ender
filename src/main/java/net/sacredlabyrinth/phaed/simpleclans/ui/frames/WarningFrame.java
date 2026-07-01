package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.PermissionLevel;
import net.sacredlabyrinth.phaed.simpleclans.RankPermission;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuContext;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuDefinition;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuManager;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class WarningFrame extends SCFrame {

    private final SimpleClans plugin = SimpleClans.getInstance();
    private final MenuManager menuManager;
    private final Object permission;

    public WarningFrame(@NotNull SCFrame parent, @NotNull Player viewer, @Nullable Object permission) {
        super(parent, viewer);
        this.menuManager = plugin.getMenuManager();
        this.permission = permission;
    }

    @Override
    public void createComponents() {
        for (int slot = 45; slot < 54; slot++) {
            if (slot == 49) {
                continue;
            }
            add(Components.getPanelComponent(slot));
        }
        add(Components.getBackComponent(getParent(), 49, getViewer()));

        MenuContext context = new MenuContext(getViewer());
        MenuDefinition menu = menuManager.getRequiredMenu("warning");
        if (permission == null) {
            SCComponent verified = menuManager.getComponentFactory()
                    .buildComponent(menu.getItem("not_verified"), this, getViewer(), context);
            add(verified);
            return;
        }

        String templateId = "no_permission";
        if (permission instanceof String) {
            ClanPlayer cp = plugin.getClanManager().getAnyClanPlayer(getViewer().getUniqueId());
            if (((String) permission).contains("simpleclans.leader") && !cp.isLeader()) {
                templateId = "no_permission_leader";
            }
        } else if (permission instanceof RankPermission) {
            templateId = "no_permission_rank";
            RankPermission rankPermission = (RankPermission) permission;
            String level = rankPermission.getPermissionLevel() == PermissionLevel.LEADER
                    ? menuManager.getCommon("leader") : menuManager.getCommon("trusted");
            context.putPlaceholder("level", level);
            context.putPlaceholder("permission", rankPermission.toString());
        }

        SCComponent component = menuManager.getComponentFactory()
                .buildTemplate(menu, templateId, 22, this, getViewer(), context);
        if (component == null) {
            component = menuManager.getComponentFactory()
                    .buildComponent(menu.getItem("no_permission"), this, getViewer(), context);
        }
        add(component);
    }

    @Override
    public @NotNull String getTitle() {
        return menuManager.resolveTitle("warning", getViewer(), new MenuContext(getViewer()));
    }

    @Override
    public int getSize() {
        return menuManager.getRequiredMenu("warning").getSize();
    }
}

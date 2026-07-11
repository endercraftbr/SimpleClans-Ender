package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.frames.Components;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class YamlMenuFrame extends SCFrame {

    private final String menuId;
    private final MenuManager menuManager;
    private final MenuContext context;

    public YamlMenuFrame(@Nullable SCFrame parent, @NotNull Player viewer, @NotNull String menuId) {
        this(parent, viewer, menuId, createContext(viewer));
    }

    public YamlMenuFrame(@Nullable SCFrame parent, @NotNull Player viewer, @NotNull String menuId,
                         @NotNull MenuContext context) {
        super(parent, viewer);
        this.menuId = menuId;
        this.menuManager = SimpleClans.getInstance().getMenuManager();
        this.context = context;
    }

    @NotNull
    private static MenuContext createContext(@NotNull Player viewer) {
        MenuContext context = new MenuContext(viewer);
        SimpleClans plugin = SimpleClans.getInstance();
        if (plugin.getClanManager() != null) {
            ClanPlayer cp = plugin.getClanManager().getCreateClanPlayer(viewer.getUniqueId());
            context.setClan(cp.getClan());
        }
        return context;
    }

    @Override
    public void createComponents() {
        MenuDefinition menu = menuManager.getRequiredMenu(menuId);
        addPanelRowIfNeeded(menu);
        menuManager.getComponentFactory().addMenuItems(this, menuId, getViewer(), context);
    }

    private void addPanelRowIfNeeded(@NotNull MenuDefinition menu) {
        if (menu.getSize() < 36 || getParent() == null) {
            return;
        }
        int rowStart = menu.getSize() - 9;
        int backSlot = rowStart + 4;
        for (int slot = rowStart; slot < menu.getSize(); slot++) {
            if (slot == backSlot) {
                continue;
            }
            final int panelSlot = slot;
            boolean hasItem = menu.getItems().values().stream().anyMatch(item -> item.getSlot() == panelSlot);
            if (!hasItem) {
                add(Components.getPanelComponent(slot));
            }
        }
        if (menu.getItems().values().stream().noneMatch(item -> item.getSlot() == backSlot)) {
            add(Components.getBackComponent(getParent(), backSlot, getViewer()));
        }
    }

    @NotNull
    public MenuContext getContext() {
        return context;
    }

    @NotNull
    public String getMenuId() {
        return menuId;
    }

    @Override
    public @NotNull String getTitle() {
        return menuManager.resolveTitle(menuId, getViewer(), context);
    }

    @Override
    public int getSize() {
        return menuManager.getRequiredMenu(menuId).getSize();
    }
}

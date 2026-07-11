package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;

public abstract class HybridMenuFrame extends SCFrame {

    protected final MenuManager menuManager;
    protected final String menuId;
    protected final MenuContext context;

    protected HybridMenuFrame(@Nullable SCFrame parent, @NotNull Player viewer, @NotNull String menuId,
                              @NotNull MenuContext context) {
        super(parent, viewer);
        this.menuManager = SimpleClans.getInstance().getMenuManager();
        this.menuId = menuId;
        this.context = context;
    }

    @NotNull
    protected MenuDefinition menu() {
        return menuManager.getRequiredMenu(menuId);
    }

    @NotNull
    public MenuContext getContext() {
        return context;
    }

    protected void addConfiguredItems() {
        menuManager.getComponentFactory().addMenuItems(this, menuId, getViewer(), context);
    }

    @Override
    public @NotNull String getTitle() {
        return menuManager.resolveTitle(menuId, getViewer(), context);
    }

    @Override
    public int getSize() {
        return menu().getSize();
    }
}

package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuContext;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuManager;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ConfirmationFrame extends SCFrame {

    private final Runnable listener;
    private final MenuManager menuManager;

    public ConfirmationFrame(@Nullable SCFrame parent, @NotNull Player viewer, @Nullable Runnable listener) {
        super(parent, viewer);
        this.listener = listener;
        this.menuManager = SimpleClans.getInstance().getMenuManager();
    }

    @Override
    public @NotNull String getTitle() {
        return menuManager.resolveTitle("confirmation", getViewer(), new MenuContext(getViewer()));
    }

    @Override
    public int getSize() {
        return menuManager.getRequiredMenu("confirmation").getSize();
    }

    @Override
    public void createComponents() {
        MenuContext context = new MenuContext(getViewer());
        menuManager.getComponentFactory().addMenuItems(this, "confirmation", getViewer(), context);
        SCComponent confirm = getComponent(12);
        if (confirm != null && listener != null) {
            confirm.setListener(ClickType.LEFT, listener);
        }
        SCComponent cancel = getComponent(14);
        if (cancel != null) {
            cancel.setListener(ClickType.LEFT, () -> InventoryDrawer.open(getParent()));
        }
    }
}

package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.Request;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryController;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuContext;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuDefinition;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuManager;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.COMMANDS_ACCEPT;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.COMMANDS_DENY;

public class PendingInvitesFrame extends HybridMenuFrame {

    private final SimpleClans plugin = SimpleClans.getInstance();

    public PendingInvitesFrame(net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame parent, Player viewer) {
        super(parent, viewer, "pending-invites", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        context.putPlaceholder("accept_command",
                InventoryController.getExecutableAlias(plugin.getSettingsManager().getString(COMMANDS_ACCEPT)));
        context.putPlaceholder("deny_command",
                InventoryController.getExecutableAlias(plugin.getSettingsManager().getString(COMMANDS_DENY)));
    }

    @Override
    public void createComponents() {
        addFooter();
        Optional<Request> invite = plugin.getRequestManager().getPendingInvite(getViewer().getName());
        if (!invite.isPresent()) {
            addTemplateItem("empty", 13);
            return;
        }
        Request request = invite.get();
        context.putPlaceholder("clan_name", request.getClan().getName());
        context.putPlaceholder("requester", request.getRequester().getName());
        addTemplateItem("pending", 13);
        addConfiguredItems();
    }

    private void addFooter() {
        for (int slot = 27; slot < 36; slot++) {
            if (slot == 31) {
                continue;
            }
            add(Components.getPanelComponent(slot));
        }
        add(Components.getBackComponent(getParent(), 31, getViewer()));
    }

    private void addTemplateItem(@NotNull String templateId, int slot) {
        MenuDefinition menu = menu();
        SCComponent component = menuManager.getComponentFactory()
                .buildTemplate(menu, templateId, slot, this, getViewer(), context);
        if (component != null) {
            add(component);
        }
    }
}

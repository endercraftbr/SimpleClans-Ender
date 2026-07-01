package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.Request;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryController;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponentImpl;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.COMMANDS_ACCEPT;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.COMMANDS_DENY;

public class PendingInvitesFrame extends SCFrame {

    private final SimpleClans plugin = SimpleClans.getInstance();

    public PendingInvitesFrame(SCFrame parent, Player viewer) {
        super(parent, viewer);
    }

    @Override
    public void createComponents() {
        addFooter();

        Optional<Request> invite = plugin.getRequestManager().getPendingInvite(getViewer().getName());
        if (!invite.isPresent()) {
            addEmptyInvite();
            return;
        }

        addInvite(invite.get());
        addAccept();
        addDeny();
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

    private void addEmptyInvite() {
        SCComponent empty = new SCComponentImpl(lang("gui.pending.invites.empty.title", getViewer()),
                Collections.singletonList(lang("gui.pending.invites.empty.lore", getViewer())), XMaterial.PAPER, 13);
        add(empty);
    }

    private void addInvite(@NotNull Request invite) {
        SCComponent pending = new SCComponentImpl(lang("gui.pending.invites.pending.title", getViewer()),
                Arrays.asList(
                        lang("gui.pending.invites.pending.lore.clan", getViewer(), invite.getClan().getName()),
                        lang("gui.pending.invites.pending.lore.requester", getViewer(), invite.getRequester().getName()),
                        lang("gui.pending.invites.pending.lore.action", getViewer())),
                XMaterial.PAPER, 13);
        add(pending);
    }

    private void addAccept() {
        SCComponent accept = new SCComponentImpl(lang("gui.pending.invites.accept.title", getViewer()),
                Collections.singletonList(lang("gui.pending.invites.accept.lore", getViewer())), XMaterial.EMERALD, 12);
        accept.setListener(ClickType.LEFT, () -> runRootCommand(plugin.getSettingsManager().getString(COMMANDS_ACCEPT)));
        add(accept);
    }

    private void addDeny() {
        SCComponent deny = new SCComponentImpl(lang("gui.pending.invites.deny.title", getViewer()),
                Collections.singletonList(lang("gui.pending.invites.deny.lore", getViewer())), XMaterial.BARRIER, 14);
        deny.setListener(ClickType.LEFT, () -> runRootCommand(plugin.getSettingsManager().getString(COMMANDS_DENY)));
        add(deny);
    }

    private void runRootCommand(@NotNull String command) {
        getViewer().performCommand(InventoryController.getExecutableAlias(command));
        getViewer().closeInventory();
    }

    @Override
    public @NotNull String getTitle() {
        return lang("gui.pending.invites.title", getViewer());
    }

    @Override
    public int getSize() {
        return 4 * 9;
    }
}

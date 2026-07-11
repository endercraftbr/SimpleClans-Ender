package net.sacredlabyrinth.phaed.simpleclans.ui.frames.staff;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryController;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponentImpl;
import net.sacredlabyrinth.phaed.simpleclans.ui.frames.Components;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;

public class PlayerDetailsFrame extends HybridMenuFrame {

    private final OfflinePlayer subject;
    private final String subjectName;

    public PlayerDetailsFrame(@NotNull Player viewer, net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame parent,
                              @NotNull OfflinePlayer subject) {
        super(parent, viewer, "staff-player-details", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        this.subject = subject;
        subjectName = SimpleClans.getInstance().getClanManager().getCreateClanPlayer(subject.getUniqueId()).getName();
        context.setTargetPlayer(subject);
        context.putPlaceholder("player_name", subjectName);
        context.putPlaceholder("price", menuManager.getCommon("none"));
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
        add(Components.getPlayerComponent(this, getViewer(), subject, 13, false));
        addConfiguredItems();
        addPromoteDemote();
    }

    private void addPromoteDemote() {
        SCComponent promoteDemote = new SCComponentImpl(
                menuManager.getRequiredMenu("player-details").getItem("promote_demote") != null
                        ? menuManager.getRequiredMenu("player-details").getItem("promote_demote").getDisplayName()
                        : "&fPromover/Rebaixar",
                Arrays.asList("&7Clique com o botão esquerdo para promover", "&7Clique com o botão direito para rebaixar"),
                XMaterial.GUNPOWDER, 28);
        promoteDemote.setConfirmationRequired(ClickType.LEFT);
        promoteDemote.setListener(ClickType.LEFT,
                () -> InventoryController.runSubcommand(getViewer(), "admin promote", true, subjectName));
        promoteDemote.setPermission(ClickType.LEFT, "simpleclans.admin.promote");
        promoteDemote.setListener(ClickType.RIGHT,
                () -> InventoryController.runSubcommand(getViewer(), "admin demote", true, subjectName));
        promoteDemote.setConfirmationRequired(ClickType.RIGHT);
        promoteDemote.setPermission(ClickType.RIGHT, "simpleclans.admin.demote");
        add(promoteDemote);
    }
}

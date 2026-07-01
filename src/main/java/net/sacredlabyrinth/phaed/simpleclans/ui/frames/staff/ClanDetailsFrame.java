package net.sacredlabyrinth.phaed.simpleclans.ui.frames.staff;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryController;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponentImpl;
import net.sacredlabyrinth.phaed.simpleclans.ui.frames.Components;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class ClanDetailsFrame extends HybridMenuFrame {

    private final Clan clan;

    public ClanDetailsFrame(@Nullable net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame parent,
                            @NotNull Player viewer, @NotNull Clan clan) {
        super(parent, viewer, "staff-clan-details", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        this.clan = clan;
        context.setClan(clan);
        context.putPlaceholder("tag", ChatUtils.stripColors(clan.getColorTag()));
        context.putPlaceholder("name", clan.getName());
        context.putPlaceholder("balance", clan.getBalanceFormatted());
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
        add(Components.getClanComponent(this, getViewer(), clan, 13, false));
        addConfiguredItems();
        addHome();
        addBank();
        addVerify();
    }

    private void addHome() {
        List<String> lore = new ArrayList<>();
        lore.add("&7Clique com o botão esquerdo para se teleportar para a base deste clã");
        lore.add("&7Clique com o botão direito para definir a base deste clã");
        SCComponent home = new SCComponentImpl("&fBase", lore,
                Objects.requireNonNull(XMaterial.MAGENTA_BED.parseMaterial()), 30);
        home.setListener(ClickType.LEFT, () -> InventoryController.runSubcommand(getViewer(),
                "mod home tp", false, clan.getTag()));
        home.setPermission(ClickType.LEFT, "simpleclans.mod.hometp");
        home.setListener(ClickType.RIGHT, () -> InventoryController.runSubcommand(getViewer(),
                "mod home set", false, clan.getTag()));
        home.setPermission(ClickType.RIGHT, "simpleclans.mod.home");
        home.setConfirmationRequired(ClickType.RIGHT);
        add(home);
    }

    private void addBank() {
        SCComponent bank = new SCComponentImpl("&fBanco",
                Collections.singletonList("&7Saldo: &b" + clan.getBalanceFormatted()),
                XMaterial.GOLD_INGOT, 40);
        add(bank);
    }

    private void addVerify() {
        boolean verified = clan.isVerified();
        XMaterial material = verified ? XMaterial.REDSTONE_TORCH : XMaterial.LEVER;
        String title = verified ? "&fVerificado" : "&fNão verificado";
        List<String> lore = verified ? null : Collections.singletonList("&7Clique com o botão esquerdo para verificar este clã");
        SCComponent verify = new SCComponentImpl(title, lore, material, 32);
        if (!verified) {
            verify.setPermission(ClickType.LEFT, "simpleclans.mod.verify");
            verify.setConfirmationRequired(ClickType.LEFT);
            verify.setListener(ClickType.LEFT, () -> InventoryController.runSubcommand(getViewer(),
                    "mod verify", false, clan.getTag()));
        }
        add(verify);
    }
}

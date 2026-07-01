package net.sacredlabyrinth.phaed.simpleclans.ui.frames.staff;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryController;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.frames.Components;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.Collectors;

public class ClanListFrame extends HybridMenuFrame {

    private final Type type;
    private final @Nullable OfflinePlayer toPlace;
    private final List<Clan> clans;
    private final Paginator paginator;

    public ClanListFrame(@Nullable SCFrame parent, @NotNull Player viewer, @NotNull Type type,
                         @Nullable OfflinePlayer toPlace) {
        super(parent, viewer, type == Type.UNVERIFIED ? "staff-clan-list" : "clan-list",
                SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        this.type = type;
        this.toPlace = toPlace;
        SimpleClans plugin = SimpleClans.getInstance();
        List<Clan> allClans = plugin.getClanManager().getClans();
        if (type == Type.UNVERIFIED) {
            clans = allClans.stream().filter(c -> !c.isVerified()).collect(Collectors.toList());
        } else {
            clans = allClans;
        }
        paginator = new Paginator(Components.LIST_PAGE_SIZE, clans);
        plugin.getClanManager().sortClansByName(clans, true);
        context.putPlaceholder("total", String.valueOf(clans.size()));
        if (toPlace != null) {
            context.putPlaceholder("player_name", toPlace.getName());
        }
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            int slot = Components.getListSlot(paginator, i);
            Clan clan = clans.get(i);
            SCComponent c = Components.getClanComponent(this, getViewer(), clan, slot, false);
            if (type != Type.PLACE) {
                c.setListener(ClickType.LEFT, () ->
                        InventoryDrawer.open(new ClanDetailsFrame(this, getViewer(), clan)));
            } else if (toPlace != null) {
                c.setListener(ClickType.LEFT, () -> InventoryController.runSubcommand(getViewer(),
                        "mod place", false, toPlace.getName(), clan.getTag()));
                c.setConfirmationRequired(ClickType.LEFT);
                c.setPermission(ClickType.LEFT, "simpleclans.mod.place");
            }
            add(c);
        }
    }

    @Override
    public String getTitle() {
        if (type == Type.PLACE && toPlace != null) {
            return menuManager.getPlaceholderResolver().resolve("Selecione o novo clã de {player_name}", getViewer(), context);
        }
        if (type == Type.UNVERIFIED) {
            return menuManager.getPlaceholderResolver().resolve("Clãs Não-Verificados - Total: {total}", getViewer(), context);
        }
        return super.getTitle();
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

    public enum Type {
        ALL, UNVERIFIED, PLACE
    }
}

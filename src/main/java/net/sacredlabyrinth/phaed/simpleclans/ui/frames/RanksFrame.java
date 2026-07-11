package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.Rank;
import net.sacredlabyrinth.phaed.simpleclans.RankPermission;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryController;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuContext;
import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class RanksFrame extends HybridMenuFrame {

    private final OfflinePlayer toEdit;
    private final List<net.sacredlabyrinth.phaed.simpleclans.Rank> ranks;
    private final Paginator paginator;

    public RanksFrame(SCFrame parent, Player viewer, net.sacredlabyrinth.phaed.simpleclans.Clan subject,
                      @Nullable OfflinePlayer toEdit) {
        super(parent, viewer, "ranks", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        this.toEdit = toEdit;
        context.setClan(subject);
        ranks = subject != null ? subject.getRanks() : new ArrayList<>();
        paginator = new Paginator(Components.LIST_PAGE_SIZE, ranks);
        if (toEdit != null) {
            String rank = SimpleClans.getInstance().getClanManager().getCreateClanPlayer(toEdit.getUniqueId()).getRankId();
            context.putPlaceholder("current_rank", rank);
        }
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
        addConfiguredItems();

        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            int slot = Components.getListSlot(paginator, i);
            Rank rank = ranks.get(i);
            MenuContext entryContext = context.copy();
            entryContext.putPlaceholder("rank_name", rank.getName());
            entryContext.putPlaceholder("rank_id", rank.getName());
            entryContext.putPlaceholder("display_name", ChatUtils.parseColors(rank.getDisplayName()));
            entryContext.putPlaceholder("target_name", toEdit != null ? toEdit.getName() : "");

            String template = toEdit == null ? "rank_entry" : "rank_assign_entry";
            SCComponent component = menuManager.getComponentFactory()
                    .buildTemplate(menu(), template, slot, this, getViewer(), entryContext);
            if (component == null) {
                continue;
            }
            if (toEdit != null) {
                component.setListener(ClickType.LEFT, () -> InventoryController.runSubcommand(getViewer(),
                        "rank assign", true, toEdit.getName(), rank.getName()));
            } else {
                component.setListener(ClickType.LEFT, () -> InventoryDrawer.open(new PermissionsFrame(this, getViewer(), rank)));
            }
            component.setVerifiedOnly(ClickType.LEFT);
            component.setVerifiedOnly(ClickType.RIGHT);
            add(component);
        }
    }

    @Override
    public String getTitle() {
        if (toEdit != null) {
            return menuManager.getPlaceholderResolver().resolve("Definir Cargo - Atual: {current_rank}", getViewer(), context);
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
}

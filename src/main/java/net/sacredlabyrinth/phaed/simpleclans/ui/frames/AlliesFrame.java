package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryController;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponentImpl;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuContext;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.List;

public class AlliesFrame extends HybridMenuFrame {

    private final SimpleClans plugin = SimpleClans.getInstance();
    private final Paginator paginator;
    private final List<String> allies;
    private final Clan subject;
    private final boolean includeManagementItems;

    public AlliesFrame(Player viewer, SCFrame parent, Clan subject) {
        this(viewer, parent, subject, "allies", true);
    }

    public AlliesFrame(Player viewer, SCFrame parent, Clan subject, @NotNull String menuId,
                       boolean includeManagementItems) {
        super(parent, viewer, menuId, SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        this.subject = subject;
        this.includeManagementItems = includeManagementItems;
        context.setClan(subject);
        allies = subject.getAllies();
        paginator = new Paginator(Components.LIST_PAGE_SIZE, allies.size());
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
        if (includeManagementItems) {
            addConfiguredItems();
        }

        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            int slot = Components.getListSlot(paginator, i);
            String allyTag = allies.get(i);
            Clan clan = plugin.getClanManager().getClan(allyTag);
            if (clan == null) {
                SCComponent ghost = new SCComponentImpl.Builder(XMaterial.BARRIER)
                        .withDisplayName(ChatColor.RED + allyTag)
                        .withLore(Collections.singletonList(ChatColor.GRAY + "Debandado - clique para remover"))
                        .withSlot(slot)
                        .build();
                ghost.setListener(ClickType.LEFT, () -> InventoryController.runSubcommand(
                        getViewer(), "ally remove", true, allyTag));
                add(ghost);
                continue;
            }
            MenuContext entryContext = context.copy();
            entryContext.setClan(clan);
            entryContext.putPlaceholder("tag", clan.getTag());
            entryContext.putPlaceholder("name", clan.getName());
            SCComponent component = menuManager.getComponentFactory()
                    .buildTemplate(menu(), "clan_entry", slot, this, getViewer(), entryContext);
            if (component != null) {
                add(component);
            }
        }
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

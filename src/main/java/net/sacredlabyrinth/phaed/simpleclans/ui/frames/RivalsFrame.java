package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuContext;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.entity.Player;

import java.util.List;

public class RivalsFrame extends HybridMenuFrame {

    private final SimpleClans plugin = SimpleClans.getInstance();
    private final Paginator paginator;
    private final Clan subject;
    private final List<String> rivals;

    public RivalsFrame(Player viewer, SCFrame parent, Clan subject) {
        super(parent, viewer, "rivals", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        this.subject = subject;
        context.setClan(subject);
        rivals = subject.getRivals();
        paginator = new Paginator(Components.LIST_PAGE_SIZE, rivals);
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
        addConfiguredItems();

        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            int slot = Components.getListSlot(paginator, i);
            Clan clan = plugin.getClanManager().getClan(rivals.get(i));
            if (clan == null) {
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

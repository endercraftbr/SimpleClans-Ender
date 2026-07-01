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
import java.util.stream.Collectors;

public class AddAllyFrame extends HybridMenuFrame {

    private final List<Clan> notAllies;
    private final Paginator paginator;

    public AddAllyFrame(SCFrame parent, Player viewer, Clan subject) {
        super(parent, viewer, "add-ally", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        SimpleClans plugin = SimpleClans.getInstance();
        context.setClan(subject);
        notAllies = plugin.getClanManager().getClans().stream()
                .filter(c -> !c.equals(subject) && !c.isRival(subject.getTag()) && !c.isAlly(subject.getTag()))
                .collect(Collectors.toList());
        paginator = new Paginator(Components.LIST_PAGE_SIZE, notAllies);
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            int slot = Components.getListSlot(paginator, i);
            Clan clan = notAllies.get(i);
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

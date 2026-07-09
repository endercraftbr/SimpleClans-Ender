package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueDateFormat;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriod;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodType;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponentImpl;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuContext;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class LeagueHistoryFrame extends HybridMenuFrame {

    private final List<LeaguePeriod> periods;
    private final Paginator paginator;

    public LeagueHistoryFrame(SCFrame parent, Player viewer) {
        super(parent, viewer, "league-history", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        SimpleClans plugin = SimpleClans.getInstance();
        this.periods = new ArrayList<>();
        this.periods.addAll(plugin.getLeagueManager().getClosedPeriods(LeaguePeriodType.MONTHLY, 18));
        this.periods.addAll(plugin.getLeagueManager().getClosedPeriods(LeaguePeriodType.SEASON, 18));
        this.paginator = new Paginator(Components.LIST_PAGE_SIZE, periods);
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());

        if (periods.isEmpty()) {
            SCComponent empty = menuManager.getComponentFactory()
                    .buildTemplate(menu(), "empty", 22, this, getViewer(), context);
            if (empty != null) {
                add(empty);
            }
            return;
        }
        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            int slot = Components.getListSlot(paginator, i);
            LeaguePeriod period = periods.get(i);
            MenuContext entryContext = context.copy();
            entryContext.putPlaceholder("period_label", period.getDisplayName());
            entryContext.putPlaceholder("period_type", period.getType().name());
            entryContext.putPlaceholder("period_slug", period.getSlug());
            entryContext.putPlaceholder("closed_at", LeagueDateFormat.formatDisplay(period.getClosedAt()));
            entryContext.putPlaceholder("rewards_status", period.isRewardsExecuted() ? "entregues" : "pendentes");
            entryContext.setLeaguePeriodType(period.getType());
            entryContext.setLeaguePeriodSlug(period.getSlug());
            SCComponent component = menuManager.getComponentFactory()
                    .buildTemplate(menu(), "period_entry", slot, this, getViewer(), entryContext);
            if (component == null) {
                continue;
            }
            component.getItem().setType(period.getType() == LeaguePeriodType.SEASON
                    ? XMaterial.NETHER_STAR.parseMaterial() : XMaterial.BOOK.parseMaterial());
            component.setPermission(ClickType.LEFT, "simpleclans.anyone.league");
            component.setListener(ClickType.LEFT, () -> InventoryDrawer.open(
                    new LeagueRankingFrame(this, getViewer(), period.getType(), period.getSlug())));
            add(component);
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

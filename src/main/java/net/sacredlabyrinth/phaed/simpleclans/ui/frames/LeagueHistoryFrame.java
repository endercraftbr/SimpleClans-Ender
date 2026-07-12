package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.endercraft.clanleague.api.LeaguePeriodView;
import net.endercraft.clanleague.api.LeagueQueryService;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.ClanLeagueHook;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueDateFormat;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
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

    private final List<LeaguePeriodView> periods;
    private final Paginator paginator;

    public LeagueHistoryFrame(SCFrame parent, Player viewer) {
        super(parent, viewer, "league-history", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        this.periods = new ArrayList<>();
        ClanLeagueHook hook = SimpleClans.getInstance().getClanLeagueHook();
        LeagueQueryService queries = hook == null ? null : hook.queries();
        if (queries != null) {
            this.periods.addAll(queries.getClosedPeriods("MONTHLY", 18));
            this.periods.addAll(queries.getClosedPeriods("SEASON", 18));
        }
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
            LeaguePeriodView period = periods.get(i);
            MenuContext entryContext = context.copy();
            entryContext.putPlaceholder("period_label", period.getDisplayName());
            entryContext.putPlaceholder("period_type", period.getType() == null ? "" : period.getType());
            entryContext.putPlaceholder("period_slug", period.getSlug());
            entryContext.putPlaceholder("closed_at", LeagueDateFormat.formatDisplay(period.getClosedAt()));
            entryContext.setLeaguePeriodType(period.getType());
            entryContext.setLeaguePeriodSlug(period.getSlug());
            SCComponent component = menuManager.getComponentFactory()
                    .buildTemplate(menu(), "period_entry", slot, this, getViewer(), entryContext);
            if (component == null) {
                continue;
            }
            component.getItem().setType("SEASON".equalsIgnoreCase(period.getType())
                    ? XMaterial.NETHER_STAR.parseMaterial() : XMaterial.BOOK.parseMaterial());
            component.setPermission(ClickType.LEFT, "simpleclans.anyone.league");
            LeagueRankingFrame.PeriodKind kind = "SEASON".equalsIgnoreCase(period.getType())
                    ? LeagueRankingFrame.PeriodKind.SEASON : LeagueRankingFrame.PeriodKind.MONTHLY;
            component.setListener(ClickType.LEFT, () -> InventoryDrawer.open(
                    new LeagueRankingFrame(this, getViewer(), kind, period.getSlug())));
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

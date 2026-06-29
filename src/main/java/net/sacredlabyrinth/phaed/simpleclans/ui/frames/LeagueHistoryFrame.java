package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriod;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodType;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponentImpl;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

public class LeagueHistoryFrame extends SCFrame {

    private final List<LeaguePeriod> periods;
    private final Paginator paginator;

    public LeagueHistoryFrame(SCFrame parent, Player viewer) {
        super(parent, viewer);
        SimpleClans plugin = SimpleClans.getInstance();
        this.periods = new ArrayList<>();
        this.periods.addAll(plugin.getLeagueManager().getClosedPeriods(LeaguePeriodType.MONTHLY, 18));
        this.periods.addAll(plugin.getLeagueManager().getClosedPeriods(LeaguePeriodType.SEASON, 18));
        this.paginator = new Paginator(getSize() - 9, periods);
    }

    @Override
    public void createComponents() {
        for (int slot = 0; slot < 9; slot++) {
            if (slot == 2 || slot == 6 || slot == 7) {
                continue;
            }
            add(Components.getPanelComponent(slot));
        }
        add(Components.getBackComponent(getParent(), 2, getViewer()));
        add(Components.getPreviousPageComponent(6, this::previousPage, paginator, getViewer()));
        add(Components.getNextPageComponent(7, this::nextPage, paginator, getViewer()));

        if (periods.isEmpty()) {
            add(new SCComponentImpl(lang("gui.league.history.empty.title", getViewer()),
                    Arrays.asList(lang("gui.league.history.empty.lore", getViewer())), XMaterial.PAPER, 22));
            return;
        }

        int slot = 9;
        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            LeaguePeriod period = periods.get(i);
            SCComponent component = new SCComponentImpl(lang("gui.league.history.period.title", getViewer(),
                    period.getDisplayName()), Arrays.asList(
                    lang("gui.league.history.period.type", getViewer(), period.getType().name()),
                    lang("gui.league.history.period.slug", getViewer(), period.getSlug()),
                    lang("gui.league.history.period.closed", getViewer(), period.getClosedAt())),
                    XMaterial.BOOK, slot);
            component.setPermission(ClickType.LEFT, "simpleclans.anyone.league");
            component.setListener(ClickType.LEFT, () -> InventoryDrawer.open(
                    new LeagueRankingFrame(this, getViewer(), period.getType(), period.getSlug())));
            add(component);
            slot++;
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

    @Override
    public @NotNull String getTitle() {
        return lang("gui.league.history.title", getViewer());
    }

    @Override
    public int getSize() {
        return 6 * 9;
    }
}

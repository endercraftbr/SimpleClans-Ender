package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueException;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriod;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodType;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueStanding;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponentImpl;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

public class LeagueRankingFrame extends SCFrame {

    private final LeaguePeriodType type;
    private final LeaguePeriod period;
    private final List<LeagueStanding> standings;
    private final Paginator paginator;
    private final String errorKey;

    public LeagueRankingFrame(SCFrame parent, Player viewer, LeaguePeriodType type) {
        this(parent, viewer, type, null);
    }

    public LeagueRankingFrame(SCFrame parent, Player viewer, LeaguePeriodType type, String periodSlug) {
        super(parent, viewer);
        this.type = type;
        SimpleClans plugin = SimpleClans.getInstance();
        LeaguePeriod resolvedPeriod = null;
        List<LeagueStanding> resolvedStandings = Collections.emptyList();
        String resolvedError = null;
        try {
            resolvedPeriod = plugin.getLeagueManager().resolvePeriod(type, periodSlug);
            resolvedStandings = plugin.getLeagueManager().getStandings(resolvedPeriod);
        } catch (LeagueException ex) {
            resolvedError = ex.getMessageKey();
        }
        this.period = resolvedPeriod;
        this.standings = resolvedStandings;
        this.errorKey = resolvedError;
        this.paginator = new Paginator(getSize() - 9, this.standings);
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

        if (errorKey != null) {
            add(new SCComponentImpl(lang("gui.league.unavailable.title", getViewer()),
                    Collections.singletonList(lang(errorKey, getViewer())), XMaterial.BARRIER, 22));
            return;
        }
        if (standings.isEmpty()) {
            add(new SCComponentImpl(lang("gui.league.empty.title", getViewer()),
                    Collections.singletonList(lang("league.ranking.empty", getViewer())), XMaterial.PAPER, 22));
            return;
        }

        int slot = 9;
        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            LeagueStanding standing = standings.get(i);
            SCComponent component = new SCComponentImpl(
                    lang("gui.league.ranking.clan.title", getViewer(),
                            standing.getPosition(), standing.getClanTag()),
                    Arrays.asList(
                            lang("gui.league.ranking.clan.period", getViewer(), period.getDisplayName()),
                            lang("gui.league.ranking.clan.points", getViewer(), standing.getPoints()),
                            lang("gui.league.ranking.clan.entries", getViewer(), standing.getEntryCount()),
                            lang("gui.league.ranking.clan.tiebreaker", getViewer(),
                                    standing.getTieBreakerAt() == null ? "-" : standing.getTieBreakerAt().toString())),
                    XMaterial.GREEN_BANNER, slot);
            component.setLorePermission("simpleclans.anyone.league");
            component.setListener(ClickType.LEFT,
                    () -> InventoryDrawer.open(new LeagueClanDetailsFrame(this, getViewer(), period, standing)));
            add(component);
            slot++;
        }
    }

    private void previousPage() {
        if (paginator.previousPage()) {
            net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer.open(this);
        }
    }

    private void nextPage() {
        if (paginator.nextPage()) {
            net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer.open(this);
        }
    }

    @Override
    public @NotNull String getTitle() {
        if (period == null) {
            return lang(type == LeaguePeriodType.MONTHLY ? "gui.league.monthly.title" : "gui.league.season.title", getViewer());
        }
        return lang("gui.league.ranking.title", getViewer(), period.getDisplayName());
    }

    @Override
    public int getSize() {
        return 6 * 9;
    }
}

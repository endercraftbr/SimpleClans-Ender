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
import java.util.ArrayList;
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
        this.paginator = new Paginator(Components.LIST_PAGE_SIZE, this.standings);
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());

        if (errorKey != null) {
            add(new SCComponentImpl(lang("gui.league.unavailable.title", getViewer()),
                    unavailableLore(), XMaterial.BARRIER, 22));
            return;
        }
        if (standings.isEmpty()) {
            add(new SCComponentImpl(lang("gui.league.empty.title", getViewer()), emptyLore(),
                    XMaterial.LIGHT_GRAY_BANNER, 22));
            return;
        }
        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
			int slot = Components.getListSlot(paginator, i);
            LeagueStanding standing = standings.get(i);
            SCComponent component = new SCComponentImpl(
                    lang("gui.league.ranking.clan.title", getViewer(),
                            standing.getPosition(), standing.getClanTag()),
                    standingLore(standing), rankingMaterial(standing.getPosition()), slot);
            component.setLorePermission("simpleclans.anyone.league");
            component.setListener(ClickType.LEFT,
                    () -> InventoryDrawer.open(new LeagueClanDetailsFrame(this, getViewer(), period, standing)));
            add(component);
        }
    }

    private List<String> standingLore(LeagueStanding standing) {
        List<String> lore = new ArrayList<>();
        lore.add(lang("gui.league.ranking.clan.name", getViewer(), standing.getClanNameSnapshot()));
        lore.add(lang("gui.league.ranking.clan.period", getViewer(), period.getDisplayName()));
        lore.add("");
        lore.add(lang("gui.league.ranking.clan.points", getViewer(), standing.getPoints()));
        lore.add(lang("gui.league.ranking.clan.entries", getViewer(), standing.getEntryCount()));
        lore.add(lang("gui.league.ranking.clan.tiebreaker", getViewer(),
                standing.getTieBreakerAt() == null ? "-" : standing.getTieBreakerAt().toString()));
        lore.add("");
        lore.add(lang("gui.league.ranking.clan.click", getViewer()));
        return lore;
    }

    private List<String> unavailableLore() {
        return Arrays.asList(lang(errorKey, getViewer()), "", lang("gui.league.unavailable.lore", getViewer()));
    }

    private List<String> emptyLore() {
        if (period == null) {
            return Collections.singletonList(lang("league.ranking.empty", getViewer()));
        }
        return Arrays.asList(lang("league.ranking.empty", getViewer()), "",
                lang("gui.league.empty.period", getViewer(), period.getDisplayName()));
    }

    private XMaterial rankingMaterial(int position) {
        if (position == 1) {
            return XMaterial.PURPLE_BANNER;
        }
        if (position == 2) {
            return XMaterial.BLUE_BANNER;
        }
        if (position == 3) {
            return XMaterial.CYAN_BANNER;
        }
        return XMaterial.WHITE_BANNER;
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
		return Components.LIST_FRAME_SIZE;
	}
}

package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueDateFormat;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueException;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriod;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodType;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueStanding;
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

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

public class LeagueRankingFrame extends HybridMenuFrame {

    private final LeaguePeriodType type;
    private final LeaguePeriod period;
    private final List<LeagueStanding> standings;
    private final Paginator paginator;
    private final String errorKey;

    public LeagueRankingFrame(SCFrame parent, Player viewer, LeaguePeriodType type) {
        this(parent, viewer, type, null);
    }

    public LeagueRankingFrame(SCFrame parent, Player viewer, LeaguePeriodType type, String periodSlug) {
        super(parent, viewer, "league-ranking", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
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
        context.putPlaceholder("period_name", period != null ? period.getDisplayName() : type.name());
        context.setLeaguePeriodType(type);
        if (period != null) {
            context.setLeaguePeriodSlug(period.getSlug());
        }
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());

        if (errorKey != null) {
            add(new SCComponentImpl(
                    menuManager.getComponentFactory().formatTemplateName(menu(), "unavailable", getViewer(), context),
                    unavailableLore(), XMaterial.BARRIER, 22));
            return;
        }
        if (standings.isEmpty()) {
            add(new SCComponentImpl(
                    menuManager.getComponentFactory().formatTemplateName(menu(), "empty", getViewer(), context),
                    emptyLore(), XMaterial.LIGHT_GRAY_BANNER, 22));
            return;
        }
        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            int slot = Components.getListSlot(paginator, i);
            LeagueStanding standing = standings.get(i);
            MenuContext entryContext = context.copy();
            entryContext.putPlaceholder("position", String.valueOf(standing.getPosition()));
            entryContext.putPlaceholder("clan_name", standing.getClanNameSnapshot());
            entryContext.putPlaceholder("clan_tag", standing.getClanTag());
            entryContext.putPlaceholder("clan_group_id", standing.getClanGroupId());
            entryContext.putPlaceholder("clan_group_name", standing.getGroupDisplayNameSnapshot());
            entryContext.putPlaceholder("points", String.valueOf(standing.getPoints()));
            entryContext.putPlaceholder("entries", String.valueOf(standing.getEntryCount()));
            entryContext.putPlaceholder("tiebreaker", LeagueDateFormat.formatDisplay(standing.getTieBreakerAt()));
            entryContext.setLeagueClanGroupId(standing.getClanGroupId());
            entryContext.setLeagueClanId(standing.getClanId());
            entryContext.setLeagueClanTag(standing.getClanTag());
            SCComponent component = menuManager.getComponentFactory()
                    .buildTemplate(menu(), "clan_entry", slot, this, getViewer(), entryContext);
            if (component == null) {
                continue;
            }
            component.getItem().setType(rankingMaterial(standing.getPosition()).parseMaterial());
            component.setLorePermission("simpleclans.anyone.league");
            component.setListener(ClickType.LEFT,
                    () -> InventoryDrawer.open(new LeagueClanDetailsFrame(this, getViewer(), period, standing)));
            add(component);
        }
    }

    private List<String> unavailableLore() {
        return Arrays.asList(lang(errorKey, getViewer()), "", menuManager.getRequiredMenu("league-ranking")
                .getTemplate("unavailable").lore().get(0));
    }

    private List<String> emptyLore() {
        if (period == null) {
            return Collections.singletonList(lang("league.ranking.empty", getViewer()));
        }
        return Arrays.asList(lang("league.ranking.empty", getViewer()), "",
                menuManager.getPlaceholderResolver().resolve("&7Period: &b{period_name}", getViewer(), context));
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
        if (period == null) {
            return type == LeaguePeriodType.MONTHLY ? "Liga Mensal" : "Liga da Temporada";
        }
        return super.getTitle();
    }
}

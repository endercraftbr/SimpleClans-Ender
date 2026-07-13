package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.endercraft.clanleague.api.LeaguePeriodView;
import net.endercraft.clanleague.api.LeagueQueryService;
import net.endercraft.clanleague.api.LeagueStandingView;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.ClanLeagueHook;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueDateFormat;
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
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

public class LeagueRankingFrame extends HybridMenuFrame {

    public enum PeriodKind {
        MONTHLY,
        SEASON
    }

    private final PeriodKind kind;
    private final @Nullable LeaguePeriodView period;
    private final List<LeagueStandingView> standings;
    private final @Nullable String errorKey;
    private final Paginator paginator;

    public LeagueRankingFrame(SCFrame parent, Player viewer, PeriodKind kind) {
        this(parent, viewer, kind, null);
    }

    public LeagueRankingFrame(SCFrame parent, Player viewer, PeriodKind kind, @Nullable String periodSlug) {
        super(parent, viewer, "league-ranking", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        this.kind = kind;
        ClanLeagueHook hook = SimpleClans.getInstance().getClanLeagueHook();
        LeagueQueryService queries = hook == null ? null : hook.queries();
        LeaguePeriodView resolvedPeriod = null;
        List<LeagueStandingView> resolvedStandings = Collections.emptyList();
        String resolvedError = null;
        if (hook == null || !hook.isAvailable() || queries == null) {
            resolvedError = "league.disabled";
        } else {
            try {
                Optional<LeaguePeriodView> periodOptional = resolvePeriod(queries, periodSlug);
                if (!periodOptional.isPresent()) {
                    resolvedError = "league.ranking.empty";
                } else {
                    resolvedPeriod = periodOptional.get();
                    resolvedStandings = queries.getRanking(resolvedPeriod.getSlug(), Integer.MAX_VALUE);
                }
            } catch (RuntimeException ex) {
                resolvedError = "league.disabled";
            }
        }
        this.period = resolvedPeriod;
        this.standings = resolvedStandings;
        this.errorKey = resolvedError;
        this.paginator = new Paginator(Components.LIST_PAGE_SIZE, standings);
        context.putPlaceholder("period_name", period != null ? period.getDisplayName() : kind.name());
        context.setLeaguePeriodType(kind.name());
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
            LeagueStandingView standing = standings.get(i);
            MenuContext entryContext = context.copy();
            entryContext.putPlaceholder("position", String.valueOf(standing.getPosition()));
            entryContext.putPlaceholder("clan_name", standing.getClanNameSnapshot());
            entryContext.putPlaceholder("clan_tag", standing.getClanTagSnapshot());
            entryContext.putPlaceholder("clan_group_id", standing.getGroupId());
            entryContext.putPlaceholder("clan_group_name", standing.getGroupDisplayNameSnapshot());
            entryContext.putPlaceholder("points", String.valueOf(standing.getPoints()));
            entryContext.putPlaceholder("entries", String.valueOf(standing.getEntryCount()));
            entryContext.putPlaceholder("tiebreaker", LeagueDateFormat.formatDisplay(standing.getTieBreakerAt()));
            entryContext.setLeagueClanGroupId(standing.getGroupId());
            entryContext.setLeagueClanId(standing.getClanId());
            entryContext.setLeagueClanTag(standing.getClanTagSnapshot());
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

    private Optional<LeaguePeriodView> resolvePeriod(@NotNull LeagueQueryService queries, @Nullable String periodSlug) {
        if (periodSlug != null && !periodSlug.isEmpty()) {
            return queries.getPeriodBySlug(periodSlug);
        }
        return kind == PeriodKind.MONTHLY ? queries.getCurrentMonthly() : queries.getActiveSeason();
    }

    private List<String> unavailableLore() {
        return Collections.singletonList(lang(errorKey, getViewer()));
    }

    private List<String> emptyLore() {
        return Collections.singletonList(lang("league.ranking.empty", getViewer()));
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
            return kind == PeriodKind.MONTHLY ? "Liga Mensal" : "Liga da Temporada";
        }
        return super.getTitle();
    }
}

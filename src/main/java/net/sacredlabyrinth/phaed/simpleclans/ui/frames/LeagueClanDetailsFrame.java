package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.endercraft.clanleague.api.LeagueHistoryEntryView;
import net.endercraft.clanleague.api.LeaguePeriodView;
import net.endercraft.clanleague.api.LeagueQueryService;
import net.endercraft.clanleague.api.LeagueStandingView;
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
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class LeagueClanDetailsFrame extends HybridMenuFrame {

    private final @Nullable LeaguePeriodView period;
    private final LeagueStandingView standing;
    private final List<LeagueHistoryEntryView> entries;
    private final List<BalanceSnapshot> balances;
    private final Paginator paginator;

    public LeagueClanDetailsFrame(SCFrame parent, Player viewer, @Nullable LeaguePeriodView period,
                                  @NotNull LeagueStandingView standing) {
        super(parent, viewer, "league-clan-details",
                SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        this.period = period;
        this.standing = standing;
        List<LeagueHistoryEntryView> history = loadHistory(period, standing);
        this.balances = computeRunningBalances(history);
        this.entries = new ArrayList<>(history);
        Collections.reverse(this.entries);
        Collections.reverse(this.balances);
        this.paginator = new Paginator(Components.LIST_PAGE_SIZE, entries);
        context.putPlaceholder("clan_name", standing.getClanNameSnapshot());
        context.putPlaceholder("clan_tag", standing.getClanTagSnapshot());
        context.putPlaceholder("clan_group_id", standing.getGroupId());
        context.putPlaceholder("clan_group_name", standing.getGroupDisplayNameSnapshot());
        context.putPlaceholder("position", String.valueOf(standing.getPosition()));
        context.putPlaceholder("points", String.valueOf(standing.getPoints()));
        context.putPlaceholder("period_name", period == null ? "" : period.getDisplayName());
        context.setLeaguePeriodType(period == null ? null : period.getType());
        if (period != null) {
            context.setLeaguePeriodSlug(period.getSlug());
        }
        context.setLeagueClanGroupId(standing.getGroupId());
        context.setLeagueClanId(standing.getClanId());
        context.setLeagueClanTag(standing.getClanTagSnapshot());
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
        addSummary();
        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            int slot = Components.getListSlot(paginator, i);
            LeagueHistoryEntryView entry = entries.get(i);
            BalanceSnapshot balance = balances.get(i);
            MenuContext entryContext = context.copy();
            int delta = entry.getPointsDelta();
            entryContext.putPlaceholder("delta", String.valueOf(Math.abs(delta)));
            entryContext.putPlaceholder("delta_signed", (delta >= 0 ? "+" : "") + delta);
            entryContext.putPlaceholder("balance_before", String.valueOf(balance.balanceBefore));
            entryContext.putPlaceholder("balance_after", String.valueOf(balance.balanceAfter));
            entryContext.putPlaceholder("date", LeagueDateFormat.formatDisplay(entry.getCreatedAt()));
            entryContext.putPlaceholder("reason", entry.getReason());
            entryContext.putPlaceholder("author", entry.getCreatedBy());
            entryContext.putPlaceholder("server", entry.getServerName());
            entryContext.putPlaceholder("entry_id", String.valueOf(entry.getId()));
            entryContext.putPlaceholder("operation", entry.getOperation());
            SCComponent component = menuManager.getComponentFactory()
                    .buildTemplate(menu(), "entry", slot, this, getViewer(), entryContext);
            if (component == null) {
                continue;
            }
            component.getItem().setType(delta >= 0 ? XMaterial.LIME_DYE.parseMaterial() : XMaterial.RED_DYE.parseMaterial());
            if (!getViewer().hasPermission("simpleclans.admin.league")) {
                stripAdminLore(component);
            }
            add(component);
        }
    }

    private List<LeagueHistoryEntryView> loadHistory(@Nullable LeaguePeriodView period,
                                                     @NotNull LeagueStandingView standing) {
        if (period == null) {
            return Collections.emptyList();
        }
        ClanLeagueHook hook = SimpleClans.getInstance().getClanLeagueHook();
        LeagueQueryService queries = hook == null ? null : hook.queries();
        if (queries == null) {
            return Collections.emptyList();
        }
        return queries.getHistory(standing.getGroupId(), standing.getClanId(), period.getSlug(), Integer.MAX_VALUE);
    }

    private void addSummary() {
        SCComponent summary = menuManager.getComponentFactory()
                .buildTemplate(menu(), "summary", 42, this, getViewer(), context);
        if (summary != null) {
            add(summary);
        }
    }

    private void stripAdminLore(SCComponent component) {
        ItemMeta meta = component.getItemMeta();
        if (meta == null || meta.getLore() == null) {
            return;
        }
        List<String> lore = new ArrayList<>(meta.getLore());
        lore.removeIf(line -> line.contains("Autor:") || line.contains("Servidor:")
                || line.contains("ID do registro:") || line.contains("Operação:"));
        meta.setLore(lore);
        component.setItemMeta(meta);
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

    private static List<BalanceSnapshot> computeRunningBalances(@NotNull List<LeagueHistoryEntryView> history) {
        List<BalanceSnapshot> snapshots = new ArrayList<>();
        int running = 0;
        for (LeagueHistoryEntryView entry : history) {
            int before = running;
            running += entry.getPointsDelta();
            snapshots.add(new BalanceSnapshot(before, running));
        }
        return snapshots;
    }

    private static final class BalanceSnapshot {
        private final int balanceBefore;
        private final int balanceAfter;

        private BalanceSnapshot(int balanceBefore, int balanceAfter) {
            this.balanceBefore = balanceBefore;
            this.balanceAfter = balanceAfter;
        }
    }
}

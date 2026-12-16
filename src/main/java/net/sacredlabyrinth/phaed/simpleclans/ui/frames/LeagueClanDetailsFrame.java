package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueDateFormat;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriod;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodType;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePointBalance;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePointEntry;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueStanding;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponentImpl;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuContext;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class LeagueClanDetailsFrame extends HybridMenuFrame {

    private final LeaguePeriod period;
    private final LeagueStanding standing;
    private final List<LeaguePointEntry> entries;
    private final List<LeaguePointBalance.Snapshot> balances;
    private final Paginator paginator;

    public LeagueClanDetailsFrame(SCFrame parent, Player viewer, LeaguePeriod period, LeagueStanding standing) {
        super(parent, viewer, "league-clan-details",
                SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        this.period = period;
        this.standing = standing;
        List<LeaguePointEntry> history = SimpleClans.getInstance().getLeagueManager()
                .getPublicHistory(period, standing.getClanGroupId(), standing.getClanId());
        this.balances = LeaguePointBalance.computeRunningBalances(history);
        this.entries = new ArrayList<>(history);
        Collections.reverse(this.entries);
        Collections.reverse(this.balances);
        this.paginator = new Paginator(Components.LIST_PAGE_SIZE, entries);
        context.putPlaceholder("clan_name", standing.getClanNameSnapshot());
        context.putPlaceholder("clan_tag", standing.getClanTag());
        context.putPlaceholder("clan_group_id", standing.getClanGroupId());
        context.putPlaceholder("clan_group_name", standing.getGroupDisplayNameSnapshot());
        context.putPlaceholder("position", String.valueOf(standing.getPosition()));
        context.putPlaceholder("points", String.valueOf(standing.getPoints()));
        context.putPlaceholder("period_name", period.getDisplayName());
        context.putPlaceholder("entries", String.valueOf(standing.getEntryCount()));
        context.setLeaguePeriodType(period.getType());
        context.setLeaguePeriodSlug(period.getSlug());
        context.setLeagueClanGroupId(standing.getClanGroupId());
        context.setLeagueClanId(standing.getClanId());
        context.setLeagueClanTag(standing.getClanTag());
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
        addSummary();
        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            int slot = Components.getListSlot(paginator, i);
            LeaguePointEntry entry = entries.get(i);
            LeaguePointBalance.Snapshot balance = balances.get(i);
            MenuContext entryContext = context.copy();
            int delta = entry.getPointsDelta();
            entryContext.putPlaceholder("delta", String.valueOf(Math.abs(delta)));
            entryContext.putPlaceholder("delta_signed", (delta >= 0 ? "+" : "") + delta);
            entryContext.putPlaceholder("balance_before", String.valueOf(balance.getBalanceBefore()));
            entryContext.putPlaceholder("balance_after", String.valueOf(balance.getBalanceAfter()));
            entryContext.putPlaceholder("date", LeagueDateFormat.formatDisplay(entry.getCreatedAt()));
            entryContext.putPlaceholder("reason", entry.getReason());
            entryContext.putPlaceholder("author", entry.getCreatedBy());
            entryContext.putPlaceholder("server", entry.getServerName());
            entryContext.putPlaceholder("entry_id", String.valueOf(entry.getId()));
            entryContext.putPlaceholder("operation", entry.getOperation().name());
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

    private void addSummary() {
        SCComponent summary = menuManager.getComponentFactory()
                .buildTemplate(menu(), "summary", 42, this, getViewer(), context);
        if (summary == null) {
            return;
        }
        ItemMeta meta = summary.getItemMeta();
        if (meta != null) {
            List<String> lore = meta.getLore() != null ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
            lore.add("");
            lore.addAll(menuManager.buildLeagueRewardLines(period.getType()));
            meta.setLore(lore);
            summary.setItemMeta(meta);
        }
        add(summary);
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
}

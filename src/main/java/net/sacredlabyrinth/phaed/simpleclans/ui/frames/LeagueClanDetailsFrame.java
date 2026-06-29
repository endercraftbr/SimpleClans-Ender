package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriod;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePointEntry;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueStanding;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponentImpl;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

public class LeagueClanDetailsFrame extends SCFrame {

    private final LeaguePeriod period;
    private final LeagueStanding standing;
    private final List<LeaguePointEntry> entries;
    private final Paginator paginator;

    public LeagueClanDetailsFrame(SCFrame parent, Player viewer, LeaguePeriod period, LeagueStanding standing) {
        super(parent, viewer);
        this.period = period;
        this.standing = standing;
        this.entries = SimpleClans.getInstance().getLeagueManager().getPublicHistory(period, standing.getClanTag());
        this.paginator = new Paginator(getSize() - 9, entries);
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

        add(new SCComponentImpl(lang("gui.league.clan.details.summary.title", getViewer(), standing.getClanTag()),
                summaryLore(), XMaterial.EMERALD, 4));

        int slot = 9;
        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            LeaguePointEntry entry = entries.get(i);
            add(new SCComponentImpl(lang("gui.league.clan.details.entry.title", getViewer(), entry.getPointsDelta()),
                    entryLore(entry), XMaterial.PAPER, slot));
            slot++;
        }
    }

    private List<String> summaryLore() {
        List<String> lore = new ArrayList<>();
        lore.add(lang("gui.league.clan.details.position", getViewer(), standing.getPosition()));
        lore.add(lang("gui.league.clan.details.points", getViewer(), standing.getPoints()));
        lore.add(lang("gui.league.clan.details.period", getViewer(), period.getDisplayName()));
        lore.add(lang("gui.league.clan.details.entries", getViewer(), standing.getEntryCount()));
        return lore;
    }

    private List<String> entryLore(LeaguePointEntry entry) {
        List<String> lore = new ArrayList<>();
        lore.add(lang("gui.league.clan.details.entry.date", getViewer(), entry.getCreatedAt()));
        lore.add(lang("gui.league.clan.details.entry.reason", getViewer(), entry.getReason()));
        if (getViewer().hasPermission("simpleclans.admin.league")) {
            lore.add(lang("gui.league.clan.details.entry.author", getViewer(), entry.getCreatedBy()));
            lore.add(lang("gui.league.clan.details.entry.server", getViewer(), entry.getServerName()));
            lore.add(lang("gui.league.clan.details.entry.id", getViewer(), entry.getId()));
            lore.add(lang("gui.league.clan.details.entry.operation", getViewer(), entry.getOperation().name()));
        }
        return lore;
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
        return lang("gui.league.clan.details.title", getViewer(), standing.getClanTag());
    }

    @Override
    public int getSize() {
        return 6 * 9;
    }
}

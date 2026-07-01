package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriod;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePointEntry;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueReward;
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
        this.paginator = new Paginator(Components.LIST_PAGE_SIZE, entries);
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());

        add(new SCComponentImpl(lang("gui.league.clan.details.summary.title", getViewer(), standing.getClanTag()),
                summaryLore(), XMaterial.EMERALD, 42));
        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
			int slot = Components.getListSlot(paginator, i);
            LeaguePointEntry entry = entries.get(i);
            add(new SCComponentImpl(lang("gui.league.clan.details.entry.title", getViewer(), entry.getPointsDelta()),
                    entryLore(entry), entry.getPointsDelta() >= 0 ? XMaterial.LIME_DYE : XMaterial.RED_DYE, slot));
        }
    }

    private List<String> summaryLore() {
        List<String> lore = new ArrayList<>();
        lore.add(lang("gui.league.clan.details.summary.clan", getViewer(), standing.getClanNameSnapshot()));
        lore.add(lang("gui.league.clan.details.position", getViewer(), standing.getPosition()));
        lore.add(lang("gui.league.clan.details.points", getViewer(), standing.getPoints()));
        lore.add(lang("gui.league.clan.details.period", getViewer(), period.getDisplayName()));
        lore.add(lang("gui.league.clan.details.entries", getViewer(), standing.getEntryCount()));
        lore.add("");
        addRewardPreview(lore);
        lore.add("");
        lore.add(lang("gui.league.clan.details.summary.click", getViewer()));
        return lore;
    }

    private void addRewardPreview(List<String> lore) {
        List<LeagueReward> rewards = SimpleClans.getInstance().getLeagueManager().getRewards(period.getType());
        if (rewards.isEmpty()) {
            lore.add(lang("gui.league.menu.rewards.empty", getViewer()));
            return;
        }
        lore.add(lang("gui.league.menu.rewards.header", getViewer()));
        for (LeagueReward reward : rewards) {
            lore.add(lang("gui.league.menu.reward.line", getViewer(), reward.getPosition(),
                    reward.getDescription().isEmpty()
                            ? lang("gui.league.menu.reward.default", getViewer())
                            : reward.getDescription().get(0)));
        }
    }

    private List<String> entryLore(LeaguePointEntry entry) {
        List<String> lore = new ArrayList<>();
        lore.add(lang(entry.getPointsDelta() >= 0
                ? "gui.league.clan.details.entry.delta.positive"
                : "gui.league.clan.details.entry.delta.negative", getViewer(), entry.getPointsDelta()));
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
		return Components.LIST_FRAME_SIZE;
	}
}

package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodType;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueReward;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponentImpl;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

public class LeagueFrame extends SCFrame {

    public LeagueFrame(SCFrame parent, Player viewer) {
        super(parent, viewer);
    }

    @Override
    public void createComponents() {
        for (int slot = 27; slot < 36; slot++) {
            if (slot == 31) {
                continue;
            }
            add(Components.getPanelComponent(slot));
        }
        add(Components.getBackComponent(getParent(), 31, getViewer()));
        addRanking(11, LeaguePeriodType.MONTHLY, "gui.league.monthly.title", "gui.league.monthly.lore",
                XMaterial.DIAMOND_SWORD);
        addRanking(15, LeaguePeriodType.SEASON, "gui.league.season.title", "gui.league.season.lore",
                XMaterial.NETHER_STAR);
        addHistory();
    }

    private void addRanking(int slot, LeaguePeriodType type, String titleKey, String loreKey, XMaterial material) {
        SCComponent component = new SCComponentImpl(lang(titleKey, getViewer()), rankingLore(type, loreKey),
                material, slot);
        component.setPermission(ClickType.LEFT, "simpleclans.anyone.league");
        component.setListener(ClickType.LEFT, () -> InventoryDrawer.open(new LeagueRankingFrame(this, getViewer(), type)));
        add(component);
    }

    private void addHistory() {
        SCComponent component = new SCComponentImpl(lang("gui.league.history.title", getViewer()),
                historyLore(), XMaterial.CLOCK, 13);
        component.setPermission(ClickType.LEFT, "simpleclans.anyone.league");
        component.setListener(ClickType.LEFT, () -> InventoryDrawer.open(new LeagueHistoryFrame(this, getViewer())));
        add(component);
    }

    private List<String> rankingLore(LeaguePeriodType type, String loreKey) {
        List<String> lore = new ArrayList<>();
        lore.add(lang(loreKey, getViewer()));
        lore.add("");
        lore.add(lang("gui.league.menu.status", getViewer()));
        addRewards(lore, type);
        lore.add("");
        lore.add(lang("gui.league.menu.click.ranking", getViewer()));
        return lore;
    }

    private List<String> historyLore() {
        List<String> lore = new ArrayList<>();
        lore.add(lang("gui.league.history.lore", getViewer()));
        lore.add("");
        lore.add(lang("gui.league.menu.history.summary", getViewer()));
        lore.add(lang("gui.league.menu.click.history", getViewer()));
        return lore;
    }

    private void addRewards(List<String> lore, LeaguePeriodType type) {
        List<LeagueReward> rewards = SimpleClans.getInstance().getLeagueManager().getRewards(type);
        if (rewards.isEmpty()) {
            lore.add(lang("gui.league.menu.rewards.empty", getViewer()));
            return;
        }
        lore.add(lang("gui.league.menu.rewards.header", getViewer()));
        for (LeagueReward reward : rewards) {
            lore.add(lang("gui.league.menu.reward.line", getViewer(), reward.getPosition(),
                    rewardDescription(reward)));
        }
    }

    private String rewardDescription(LeagueReward reward) {
        if (reward.getDescription().isEmpty()) {
            return lang("gui.league.menu.reward.default", getViewer());
        }
        return reward.getDescription().get(0);
    }

    @Override
    public @NotNull String getTitle() {
        return lang("gui.league.title", getViewer());
    }

    @Override
    public int getSize() {
        return 4 * 9;
    }
}

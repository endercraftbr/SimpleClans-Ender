package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodType;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueReward;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.GLOBAL_FRIENDLY_FIRE;

public final class MenuDynamicLoreBuilder {

    private final SimpleClans plugin = SimpleClans.getInstance();
    private final MenuManager menuManager;

    public MenuDynamicLoreBuilder(@NotNull MenuManager menuManager) {
        this.menuManager = menuManager;
    }

    @NotNull
    public List<String> build(@NotNull String type, @NotNull Player viewer, @NotNull MenuContext context,
                              @NotNull List<String> baseLore) {
        switch (type.toLowerCase()) {
            case "league-rewards-monthly":
                return appendLeagueRewards(baseLore, viewer, LeaguePeriodType.MONTHLY);
            case "league-rewards-season":
                return appendLeagueRewards(baseLore, viewer, LeaguePeriodType.SEASON);
            case "league-history":
                return appendLeagueHistory(baseLore, viewer);
            case "global-ff-status":
                return appendGlobalFfStatus(baseLore, viewer);
            default:
                return baseLore;
        }
    }

    @NotNull
    private List<String> appendLeagueRewards(@NotNull List<String> baseLore, @NotNull Player viewer,
                                             @NotNull LeaguePeriodType type) {
        List<String> lore = new ArrayList<>(baseLore);
        lore.add("");
        lore.add(menuManager.getCommon("league.menu.status"));
        addRewards(lore, type);
        lore.add("");
        lore.add(menuManager.getCommon("league.menu.click.ranking"));
        return lore;
    }

    @NotNull
    private List<String> appendLeagueHistory(@NotNull List<String> baseLore, @NotNull Player viewer) {
        List<String> lore = new ArrayList<>(baseLore);
        lore.add("");
        lore.add(menuManager.getCommon("league.menu.history.summary"));
        lore.add(menuManager.getCommon("league.menu.click.history"));
        return lore;
    }

    @NotNull
    private List<String> appendGlobalFfStatus(@NotNull List<String> baseLore, @NotNull Player viewer) {
        SettingsManager sm = plugin.getSettingsManager();
        boolean globalffAllowed = sm.is(GLOBAL_FRIENDLY_FIRE);
        String status = globalffAllowed ? menuManager.getCommon("allowed") : menuManager.getCommon("auto");
        List<String> lore = new ArrayList<>(baseLore);
        for (int i = 0; i < lore.size(); i++) {
            lore.set(i, lore.get(i).replace("{status}", status));
        }
        return lore;
    }

    private void addRewards(@NotNull List<String> lore, @NotNull LeaguePeriodType type) {
        List<LeagueReward> rewards = plugin.getLeagueManager().getRewards(type);
        if (rewards.isEmpty()) {
            lore.add(menuManager.getCommon("league.menu.rewards.empty"));
            return;
        }
        lore.add(menuManager.getCommon("league.menu.rewards.header"));
        for (LeagueReward reward : rewards) {
            String line = menuManager.getCommon("league.menu.reward.line")
                    .replace("{position}", String.valueOf(reward.getPosition()))
                    .replace("{reward}", reward.getDescription().isEmpty()
                            ? menuManager.getCommon("league.menu.reward.default")
                            : reward.getDescription().get(0));
            lore.add(line);
        }
    }
}

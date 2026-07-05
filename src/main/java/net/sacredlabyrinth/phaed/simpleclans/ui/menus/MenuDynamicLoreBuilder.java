package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodType;
import net.sacredlabyrinth.phaed.simpleclans.league.LeagueReward;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.GLOBAL_FRIENDLY_FIRE;

public final class MenuDynamicLoreBuilder {

    private static final String REWARD_PLACEHOLDER = "{league_rewards}";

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
                return expandLeagueRewards(baseLore, LeaguePeriodType.MONTHLY);
            case "league-rewards-season":
                return expandLeagueRewards(baseLore, LeaguePeriodType.SEASON);
            case "global-ff-status":
                return appendGlobalFfStatus(baseLore, viewer);
            default:
                return baseLore;
        }
    }

    @NotNull
    public List<String> buildRewardLines(@NotNull LeaguePeriodType type) {
        return buildRewardLines(plugin.getLeagueManager().getRewards(type), getRewardLoreTemplates());
    }

    @NotNull
    static List<String> buildRewardLines(@NotNull List<LeagueReward> rewards, @NotNull Map<String, String> templates) {
        if (rewards.isEmpty()) {
            String empty = templates.get("empty");
            return empty == null || empty.isEmpty()
                    ? Collections.emptyList()
                    : Collections.singletonList(ChatUtils.parseColors(empty));
        }
        List<String> lines = new ArrayList<>();
        String header = templates.get("header");
        if (header != null && !header.isEmpty()) {
            lines.add(ChatUtils.parseColors(header));
        }
        String lineTemplate = templates.get("line");
        String defaultReward = templates.getOrDefault("default", "");
        if (lineTemplate == null || lineTemplate.isEmpty()) {
            return lines;
        }
        for (LeagueReward reward : rewards) {
            String rewardText = reward.getDescription().isEmpty()
                    ? defaultReward
                    : reward.getDescription().get(0);
            lines.add(ChatUtils.parseColors(lineTemplate
                    .replace("{position}", String.valueOf(reward.getPosition()))
                    .replace("{reward}", rewardText)));
        }
        return lines;
    }

    @NotNull
    private List<String> expandLeagueRewards(@NotNull List<String> baseLore, @NotNull LeaguePeriodType type) {
        List<String> rewardLines = buildRewardLines(type);
        return expandPlaceholder(baseLore, rewardLines);
    }

    @NotNull
    static List<String> expandPlaceholder(@NotNull List<String> lore, @NotNull List<String> replacement) {
        List<String> expanded = new ArrayList<>();
        for (String line : lore) {
            if (line.contains(REWARD_PLACEHOLDER)) {
                if (replacement.isEmpty()) {
                    continue;
                }
                expanded.addAll(replacement);
            } else {
                expanded.add(line);
            }
        }
        return expanded;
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

    @NotNull
    private Map<String, String> getRewardLoreTemplates() {
        MenuDefinition leagueMenu = menuManager.getMenu("league");
        if (leagueMenu == null) {
            return Collections.emptyMap();
        }
        return leagueMenu.getRewardLore();
    }
}

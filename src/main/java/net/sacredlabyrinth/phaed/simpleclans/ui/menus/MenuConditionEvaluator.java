package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.RankPermission;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.league.ClanLeagueHook;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.LANGUAGE_SELECTOR;

public final class MenuConditionEvaluator {

    private final net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager clanManager;
    private final net.sacredlabyrinth.phaed.simpleclans.managers.PermissionsManager permissionsManager;
    private final net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager settingsManager;

    public MenuConditionEvaluator() {
        SimpleClans plugin = SimpleClans.getInstance();
        this.clanManager = plugin.getClanManager();
        this.permissionsManager = plugin.getPermissionsManager();
        this.settingsManager = plugin.getSettingsManager();
    }

    MenuConditionEvaluator(@Nullable net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager clanManager,
                           @Nullable net.sacredlabyrinth.phaed.simpleclans.managers.PermissionsManager permissionsManager,
                           @Nullable net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager settingsManager) {
        this.clanManager = clanManager;
        this.permissionsManager = permissionsManager;
        this.settingsManager = settingsManager;
    }

    public boolean matchesAll(@NotNull Player viewer, @NotNull List<String> conditions) {
        if (conditions.isEmpty()) {
            return true;
        }
        for (String condition : conditions) {
            if (!matches(viewer, condition)) {
                return false;
            }
        }
        return true;
    }

    public boolean matches(@NotNull Player viewer, @NotNull String condition) {
        String normalized = condition.trim().toLowerCase();
        if (clanManager == null) {
            if (normalized.startsWith("permission:")) {
                return permissionsManager != null
                        && permissionsManager.has(viewer, normalized.substring("permission:".length()));
            }
            if (normalized.startsWith("!")) {
                return !matches(viewer, normalized.substring(1));
            }
            return true;
        }
        ClanPlayer cp = clanManager.getCreateClanPlayer(viewer.getUniqueId());
        Clan clan = cp.getClan();

        switch (normalized) {
            case "no_clan":
                return clan == null;
            case "has_clan":
                return clan != null;
            case "staff_gui":
                return permissionsManager.has(viewer, "simpleclans.mod.staffgui");
            case "clanleague_available":
                return isClanLeagueAvailable();
            default:
                if (normalized.startsWith("permission:")) {
                    return permissionsManager.has(viewer, normalized.substring("permission:".length()));
                }
                if (normalized.startsWith("setting:")) {
                    return matchesSetting(normalized.substring("setting:".length()));
                }
                if (normalized.startsWith("!")) {
                    return !matches(viewer, normalized.substring(1));
                }
                return true;
        }
    }

    private boolean matchesSetting(@NotNull String setting) {
        if (settingsManager == null) {
            return false;
        }
        if ("language-selector".equalsIgnoreCase(setting)) {
            return settingsManager.is(LANGUAGE_SELECTOR);
        }
        return false;
    }

    private boolean isClanLeagueAvailable() {
        SimpleClans plugin = SimpleClans.getInstance();
        if (plugin == null) {
            return false;
        }
        ClanLeagueHook hook = plugin.getClanLeagueHook();
        return hook != null && hook.isAvailable();
    }

    @Nullable
    public Object resolvePermission(@Nullable String permission, @Nullable String rankPermission) {
        if (rankPermission != null && !rankPermission.isEmpty()) {
            for (RankPermission rank : RankPermission.values()) {
                if (rank.toString().equalsIgnoreCase(rankPermission)
                        || rank.name().equalsIgnoreCase(rankPermission)) {
                    return rank;
                }
            }
            return rankPermission;
        }
        return permission;
    }
}

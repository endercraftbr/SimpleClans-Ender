package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

public final class MenuContext {

    private final @NotNull Player viewer;
    private @Nullable Clan clan;
    private @Nullable OfflinePlayer targetPlayer;
    private @Nullable ClanPlayer targetClanPlayer;
    private @Nullable String leaguePeriodType;
    private @Nullable String leaguePeriodSlug;
    private @Nullable String leagueClanGroupId;
    private long leagueClanId;
    private @Nullable String leagueClanTag;
    private final Map<String, String> placeholders = new HashMap<>();

    public MenuContext(@NotNull Player viewer) {
        this.viewer = viewer;
    }

    @NotNull
    public Player getViewer() {
        return viewer;
    }

    @Nullable
    public Clan getClan() {
        return clan;
    }

    public void setClan(@Nullable Clan clan) {
        this.clan = clan;
    }

    @Nullable
    public OfflinePlayer getTargetPlayer() {
        return targetPlayer;
    }

    public void setTargetPlayer(@Nullable OfflinePlayer targetPlayer) {
        this.targetPlayer = targetPlayer;
    }

    @Nullable
    public ClanPlayer getTargetClanPlayer() {
        return targetClanPlayer;
    }

    public void setTargetClanPlayer(@Nullable ClanPlayer targetClanPlayer) {
        this.targetClanPlayer = targetClanPlayer;
    }

    @Nullable
    public String getLeaguePeriodType() {
        return leaguePeriodType;
    }

    public void setLeaguePeriodType(@Nullable String leaguePeriodType) {
        this.leaguePeriodType = leaguePeriodType;
    }

    @Nullable
    public String getLeaguePeriodSlug() {
        return leaguePeriodSlug;
    }

    public void setLeaguePeriodSlug(@Nullable String leaguePeriodSlug) {
        this.leaguePeriodSlug = leaguePeriodSlug;
    }

    @Nullable
    public String getLeagueClanGroupId() {
        return leagueClanGroupId;
    }

    public void setLeagueClanGroupId(@Nullable String leagueClanGroupId) {
        this.leagueClanGroupId = leagueClanGroupId;
    }

    public long getLeagueClanId() {
        return leagueClanId;
    }

    public void setLeagueClanId(long leagueClanId) {
        this.leagueClanId = leagueClanId;
    }

    @Nullable
    public String getLeagueClanTag() {
        return leagueClanTag;
    }

    public void setLeagueClanTag(@Nullable String leagueClanTag) {
        this.leagueClanTag = leagueClanTag;
    }

    public void putPlaceholder(@NotNull String key, @Nullable String value) {
        if (value != null) {
            placeholders.put(key, value);
        }
    }

    @Nullable
    public String getPlaceholder(@NotNull String key) {
        return placeholders.get(key);
    }

    @NotNull
    public Map<String, String> placeholders() {
        return placeholders;
    }

    @NotNull
    public MenuContext copy() {
        MenuContext copy = new MenuContext(viewer);
        copy.clan = clan;
        copy.targetPlayer = targetPlayer;
        copy.targetClanPlayer = targetClanPlayer;
        copy.leaguePeriodType = leaguePeriodType;
        copy.leaguePeriodSlug = leaguePeriodSlug;
        copy.leagueClanGroupId = leagueClanGroupId;
        copy.leagueClanId = leagueClanId;
        copy.leagueClanTag = leagueClanTag;
        copy.placeholders.putAll(placeholders);
        return copy;
    }
}

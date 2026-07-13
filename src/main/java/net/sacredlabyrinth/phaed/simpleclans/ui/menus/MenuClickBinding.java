package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;

public final class MenuClickBinding {

    private final ClickType clickType;
    private final @Nullable String permission;
    private final @Nullable String rankPermission;
    private final boolean verifiedOnly;
    private final boolean confirmation;
    private final boolean subcommandUpdate;
    private final @NotNull List<String> actions;

    public MenuClickBinding(@NotNull ClickType clickType, @Nullable String permission,
                            @Nullable String rankPermission, boolean verifiedOnly, boolean confirmation,
                            boolean subcommandUpdate, @NotNull List<String> actions) {
        this.clickType = clickType;
        this.permission = permission;
        this.rankPermission = rankPermission;
        this.verifiedOnly = verifiedOnly;
        this.confirmation = confirmation;
        this.subcommandUpdate = subcommandUpdate;
        this.actions = actions;
    }

    @NotNull
    public ClickType getClickType() {
        return clickType;
    }

    @Nullable
    public String getPermission() {
        return permission;
    }

    @Nullable
    public String getRankPermission() {
        return rankPermission;
    }

    public boolean isVerifiedOnly() {
        return verifiedOnly;
    }

    public boolean isConfirmation() {
        return confirmation;
    }

    public boolean isSubcommandUpdate() {
        return subcommandUpdate;
    }

    @NotNull
    public List<String> actions() {
        return Collections.unmodifiableList(actions);
    }
}

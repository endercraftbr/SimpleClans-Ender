package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.RolesManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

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
        if ("global-ff-status".equalsIgnoreCase(type)) {
            return appendGlobalFfStatus(baseLore, viewer);
        }
        if ("rank-permission".equalsIgnoreCase(type)) {
            return appendRankPermissionDescription(baseLore, context);
        }
        return baseLore;
    }

    @NotNull
    private List<String> appendRankPermissionDescription(@NotNull List<String> baseLore, @NotNull MenuContext context) {
        String permissionId = context.getPlaceholder("permission");
        if (permissionId == null || permissionId.isEmpty()) {
            return baseLore;
        }

        RolesManager rolesManager = plugin.getRolesManager();
        List<String> description = rolesManager.getDescriptionLines(permissionId);
        if (description.isEmpty()) {
            return baseLore;
        }

        List<String> lore = new ArrayList<>(description);
        if (!baseLore.isEmpty()) {
            lore.add("");
        }
        lore.addAll(baseLore);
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
}

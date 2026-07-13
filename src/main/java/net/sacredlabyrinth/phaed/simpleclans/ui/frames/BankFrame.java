package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.SYNC_INSTANCE_GROUP_ID;

public class BankFrame extends HybridMenuFrame {

    private final Clan clan;
    private final SettingsManager settings;

    public BankFrame(@Nullable SCFrame parent, @NotNull Player viewer, @NotNull Clan clan) {
        super(parent, viewer, "bank", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        this.clan = clan;
        this.settings = SimpleClans.getInstance().getSettingsManager();
        context.setClan(clan);
    }

    @Override
    public void createComponents() {
        for (int slot = 45; slot < 54; slot++) {
            if (slot == 49) {
                continue;
            }
            add(Components.getPanelComponent(slot));
        }
        add(Components.getBackComponent(getParent(), 49, getViewer()));
        populatePlaceholders();
        addConfiguredItems();
    }

    private void populatePlaceholders() {
        context.putPlaceholder("tag", ChatUtils.stripColors(clan.getColorTag()));
        context.putPlaceholder("name", clan.getName());
        context.putPlaceholder("balance", clan.getBalanceFormatted());
        context.putPlaceholder("withdraw_status", clan.isAllowWithdraw()
                ? menuManager.getCommon("allowed") : menuManager.getCommon("blocked"));
        context.putPlaceholder("deposit_status", clan.isAllowDeposit()
                ? menuManager.getCommon("allowed") : menuManager.getCommon("blocked"));

        String economyGroup = settings.getString(SYNC_INSTANCE_GROUP_ID);
        context.putPlaceholder("economy_group", economyGroup == null || economyGroup.isEmpty()
                ? menuManager.getCommon("none") : economyGroup);
    }
}

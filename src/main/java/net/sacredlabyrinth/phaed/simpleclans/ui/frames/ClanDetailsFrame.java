package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer.Channel;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import net.sacredlabyrinth.phaed.simpleclans.utils.CurrencyFormat;
import net.sacredlabyrinth.phaed.simpleclans.utils.VanishUtils;
import org.bukkit.entity.Player;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.*;

public class ClanDetailsFrame extends HybridMenuFrame {

    private final Clan clan;
    private final ClanPlayer cp;
    private final SettingsManager settings;

    public ClanDetailsFrame(@Nullable net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame parent,
                              @NotNull Player viewer, @NotNull Clan clan) {
        super(parent, viewer, "clan-details", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        this.clan = clan;
        this.settings = SimpleClans.getInstance().getSettingsManager();
        this.cp = SimpleClans.getInstance().getClanManager().getClanPlayer(viewer);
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
        add(Components.getClanComponent(this, getViewer(), clan, 13, false, "clan-details"));
        populatePlaceholders();
        addConfiguredItems();
        adjustVerifyItem();
    }

    private void populatePlaceholders() {
        context.putPlaceholder("tag", ChatUtils.stripColors(clan.getColorTag()));
        context.putPlaceholder("name", clan.getName());

        double homePrice = settings.is(ECONOMY_PURCHASE_HOME_TELEPORT) ? settings.getDouble(ECONOMY_HOME_TELEPORT_PRICE) : 0;
        double setPrice = settings.is(ECONOMY_PURCHASE_HOME_TELEPORT_SET) ? settings.getDouble(ECONOMY_HOME_TELEPORT_SET_PRICE) : 0;
        context.putPlaceholder("home_price", homePrice == 0 ? menuManager.getCommon("none") : CurrencyFormat.format(homePrice));
        context.putPlaceholder("set_price", setPrice == 0 ? menuManager.getCommon("none") : CurrencyFormat.format(setPrice));

        double regroupPrice = 0;
        if (settings.is(ECONOMY_PURCHASE_HOME_REGROUP)) {
            regroupPrice = settings.getDouble(ECONOMY_REGROUP_PRICE);
            if (!settings.is(ECONOMY_UNIQUE_TAX_ON_REGROUP)) {
                regroupPrice = regroupPrice * VanishUtils.getNonVanished(getViewer(), clan).size();
            }
        }
        context.putPlaceholder("regroup_price", regroupPrice == 0 ? menuManager.getCommon("none") : CurrencyFormat.format(regroupPrice));

        context.putPlaceholder("personal_ff", cp.isFriendlyFire() ? menuManager.getCommon("allowed") : menuManager.getCommon("auto"));
        context.putPlaceholder("clan_ff", clan.isFriendlyFire() ? menuManager.getCommon("allowed") : menuManager.getCommon("blocked"));
        context.putPlaceholder("balance", clan.getBalanceFormatted());
        context.putPlaceholder("withdraw_status", clan.isAllowWithdraw() ? menuManager.getCommon("allowed") : menuManager.getCommon("blocked"));
        context.putPlaceholder("deposit_status", clan.isAllowDeposit() ? menuManager.getCommon("allowed") : menuManager.getCommon("blocked"));
        context.putPlaceholder("fee_value", String.valueOf(clan.getMemberFee()));
        context.putPlaceholder("fee_status", clan.isMemberFeeEnabled() ? menuManager.getCommon("fee-enabled") : menuManager.getCommon("fee-disabled"));

        if (settings.is(REQUIRE_VERIFICATION) && settings.is(ECONOMY_PURCHASE_CLAN_VERIFY)) {
            context.putPlaceholder("verify_price", CurrencyFormat.format(settings.getDouble(ECONOMY_VERIFICATION_PRICE)));
        } else {
            context.putPlaceholder("verify_price", menuManager.getCommon("none"));
        }

        String chatCommand = settings.is(CLANCHAT_TAG_BASED) ? clan.getTag() : settings.getString(COMMANDS_CLAN_CHAT);
        context.putPlaceholder("chat_command", chatCommand);
        context.putPlaceholder("ally_command", settings.getString(COMMANDS_ALLY));
        context.putPlaceholder("join", lang("join", getViewer()));
        context.putPlaceholder("leave", lang("leave", getViewer()));
        context.putPlaceholder("clan_chat_status", Channel.CLAN.equals(cp.getChannel())
                ? menuManager.getCommon("chat-joined") : menuManager.getCommon("chat-not-joined"));
        context.putPlaceholder("ally_chat_status", Channel.ALLY.equals(cp.getChannel())
                ? menuManager.getCommon("chat-joined") : menuManager.getCommon("chat-not-joined"));
    }

    private void adjustVerifyItem() {
        SCComponent verify = getComponent(39);
        if (verify == null) {
            return;
        }
        if (clan.isVerified()) {
            verify.getItem().setType(XMaterial.REDSTONE_TORCH.parseMaterial());
            ItemMeta meta = verify.getItemMeta();
            if (meta != null) {
                meta.setDisplayName("&fVerified");
                meta.setLore(null);
                verify.setItemMeta(meta);
            }
        }
    }
}

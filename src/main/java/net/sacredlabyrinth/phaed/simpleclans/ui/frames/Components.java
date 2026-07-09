package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.Helper;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuManager;
import net.sacredlabyrinth.phaed.simpleclans.ui.*;
import net.sacredlabyrinth.phaed.simpleclans.utils.*;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.*;

public class Components {

    public static final int LIST_FRAME_SIZE = 5 * 9;
    public static final int LIST_PAGE_SIZE = 21;
    public static final int LIST_BACK_SLOT = 40;
    public static final int LIST_PREVIOUS_PAGE_SLOT = 18;
    public static final int LIST_NEXT_PAGE_SLOT = 26;

    private static final int[] LIST_ITEM_SLOTS = {
            10, 11, 12, 13, 14, 15, 16,
            19, 20, 21, 22, 23, 24, 25,
            28, 29, 30, 31, 32, 33, 34
    };

    private Components() {
    }

    public static int getListSlot(@NotNull Paginator paginator, int index) {
        return LIST_ITEM_SLOTS[index - paginator.getMinIndex()];
    }

    public static void addListControls(@NotNull SCFrame frame, @Nullable Runnable previousPage,
                                       @Nullable Runnable nextPage, @NotNull Paginator paginator,
                                       @NotNull Player viewer) {
        frame.add(getBackComponent(frame.getParent(), LIST_BACK_SLOT, viewer));
        if (paginator.hasPreviousPage()) {
            frame.add(getPreviousPageComponent(LIST_PREVIOUS_PAGE_SLOT, previousPage, paginator, viewer));
        }
        if (paginator.hasNextPage()) {
            frame.add(getNextPageComponent(LIST_NEXT_PAGE_SLOT, nextPage, paginator, viewer));
        }
    }

    public static SCComponent getPlayerComponent(SCFrame frame, Player viewer, OfflinePlayer subject, int slot,
                                                 boolean openDetails) {
        ClanPlayer cp = SimpleClans.getInstance().getClanManager().getCreateClanPlayer(subject.getUniqueId());

        return getPlayerComponent(frame, viewer, cp, slot, openDetails);
    }

    public static SCComponent getPlayerComponent(SCFrame frame, Player viewer, ClanPlayer cp, int slot,
                                                 boolean openDetails) {
        SimpleClans pl = SimpleClans.getInstance();
        MenuManager menuManager = menus();
        OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(cp.getUniqueId());
        if (menuManager == null) {
            return legacyPlayerComponent(frame, viewer, cp, slot, openDetails, offlinePlayer, pl);
        }

        net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuContext context = menuManager.createViewerContext(viewer);
        context.setTargetPlayer(offlinePlayer);
        context.setTargetClanPlayer(cp);
        context.putPlaceholder("player_name", cp.getName());
        context.putPlaceholder("clan_line", cp.getClan() == null ? common("none")
                : ChatUtils.formatClanLine(cp.getClan(), pl.getSettingsManager()));
        context.putPlaceholder("rank", ChatUtils.parseColors(cp.getRankDisplayName()));
        context.putPlaceholder("status", getPlayerStatus(viewer, cp));
        context.putPlaceholder("kdr", new DecimalFormat("#.#").format(cp.getKDR()));
        context.putPlaceholder("rival_kills", String.valueOf(cp.getRivalKills()));
        context.putPlaceholder("neutral_kills", String.valueOf(cp.getNeutralKills()));
        context.putPlaceholder("civilian_kills", String.valueOf(cp.getCivilianKills()));
        context.putPlaceholder("deaths", String.valueOf(cp.getDeaths()));
        context.putPlaceholder("join_date", cp.getJoinDateString());
        context.putPlaceholder("last_seen", cp.getLastSeenString(viewer));
        context.putPlaceholder("past_clans", cp.getPastClansString(common("past-clans-separator")));
        context.putPlaceholder("inactive", String.valueOf(cp.getInactiveDays()));
        context.putPlaceholder("max_inactive", String.valueOf(pl.getSettingsManager().getInt(PURGE_INACTIVE_PLAYER_DAYS)));

        SCComponent c = menuManager.getComponentFactory()
                .buildTemplate(menuManager.getRequiredMenu("player-details"), "player_center", slot, frame, viewer, context);
        if (c == null) {
            return legacyPlayerComponent(frame, viewer, cp, slot, openDetails, offlinePlayer, pl);
        }
        if (viewer.getUniqueId().equals(cp.getUniqueId())) {
            c.setLorePermission("simpleclans.member.lookup");
        } else {
            c.setLorePermission("simpleclans.anyone.lookup");
        }
        if (openDetails) {
            c.setListener(ClickType.LEFT,
                    () -> InventoryDrawer.open(new PlayerDetailsFrame(viewer, frame, offlinePlayer)));
        }
        return c;
    }

    private static SCComponent legacyPlayerComponent(SCFrame frame, Player viewer, ClanPlayer cp, int slot,
                                                     boolean openDetails, OfflinePlayer offlinePlayer, SimpleClans pl) {
        SCComponent c = new SCComponentImpl(cp.getName(), null, XMaterial.PLAYER_HEAD, slot);
        setOwningPlayer(c.getItem(), offlinePlayer);
        if (openDetails) {
            c.setListener(ClickType.LEFT,
                    () -> InventoryDrawer.open(new PlayerDetailsFrame(viewer, frame, offlinePlayer)));
        }
        return c;
    }

    @NotNull
    private static String getPlayerStatus(Player viewer, ClanPlayer cp) {
        if (cp.getClan() == null) {
            return common("free-agent");
        }
        if (cp.isLeader()) {
            return common("leader");
        }
        if (cp.isTrusted()) {
            return common("trusted");
        }
        if (!cp.getRankId().isEmpty()) {
            return common("in-rank");
        }
        return common("untrusted");
    }

    public static SCComponent getClanComponent(@NotNull SCFrame frame, @NotNull Player viewer,
                                               @Nullable Clan clan, int slot, boolean openDetails) {
        return getClanComponent(frame, viewer, clan, slot, openDetails, "clan-details");
    }

    public static SCComponent getClanComponent(@NotNull SCFrame frame, @NotNull Player viewer,
                                               @Nullable Clan clan, int slot, boolean openDetails,
                                               @NotNull String menuId) {
        SimpleClans pl = SimpleClans.getInstance();
        MenuManager menuManager = menus();
        if (menuManager == null) {
            ItemStack item = clan != null && clan.getBanner() != null ? clan.getBanner() : XMaterial.GREEN_BANNER.parseItem();
            return new SCComponentImpl(clan != null ? clan.getName() : common("free-agent"), null, item, slot);
        }

        net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuContext context = menuManager.createViewerContext(viewer);
        context.setClan(clan);
        String templateId = clan == null ? "free_agent" : "clan_center";
        if (clan != null) {
            context.putPlaceholder("tag", clan.getColorTag());
            context.putPlaceholder("name", clan.getName());
            context.putPlaceholder("description", clan.getDescription() != null && !clan.getDescription().isEmpty()
                    ? clan.getDescription() : common("no-description"));
            context.putPlaceholder("status", Helper.getFormattedClanStatus(clan, viewer));
            context.putPlaceholder("leaders", clan.getLeadersString("", ", "));
            context.putPlaceholder("online", String.valueOf(VanishUtils.getNonVanished(viewer, clan).size()));
            context.putPlaceholder("members", String.valueOf(clan.getMembers().size()));
            context.putPlaceholder("kdr", KDRFormat.format(clan.getTotalKDR()));
            context.putPlaceholder("rival_kills", String.valueOf(clan.getTotalRival()));
            context.putPlaceholder("neutral_kills", String.valueOf(clan.getTotalNeutral()));
            context.putPlaceholder("civilian_kills", String.valueOf(clan.getTotalCivilian()));
            context.putPlaceholder("deaths", String.valueOf(clan.getTotalDeaths()));
            context.putPlaceholder("fee_status", clan.isMemberFeeEnabled() ? common("fee-enabled") : common("fee-disabled"));
            context.putPlaceholder("fee_value", String.valueOf(clan.getMemberFee()));
            context.putPlaceholder("allies", clan.getAllies().isEmpty() ? common("none")
                    : clan.getAllyString(common("allies-separator"), viewer));
            context.putPlaceholder("rivals", clan.getRivals().isEmpty() ? common("none")
                    : clan.getRivalString(common("rivals-separator"), viewer));
            context.putPlaceholder("founded", clan.getFoundedString());
            context.putPlaceholder("inactive", String.valueOf(clan.getInactiveDays()));
            context.putPlaceholder("max_inactive", Helper.formatMaxInactiveDays(clan.getMaxInactiveDays()));
        } else {
            double price = pl.getSettingsManager().is(ECONOMY_PURCHASE_CLAN_CREATE)
                    ? pl.getSettingsManager().getDouble(ECONOMY_CREATION_PRICE) : 0;
            context.putPlaceholder("price", price == 0 ? common("none") : CurrencyFormat.format(price));
        }

        SCComponent c = menuManager.getComponentFactory()
                .buildTemplate(menuManager.getRequiredMenu(menuId), templateId, slot, frame, viewer, context);
        if (c == null) {
            ItemStack item = clan != null && clan.getBanner() != null ? clan.getBanner() : XMaterial.GREEN_BANNER.parseItem();
            return new SCComponentImpl(clan != null ? clan.getName() : common("free-agent"), null, item, slot);
        }

        if (openDetails && clan != null) {
            c.setListener(ClickType.LEFT, () -> {
                if (clan.isMember(viewer)) {
                    InventoryDrawer.open(new ClanDetailsFrame(frame, viewer, clan));
                } else {
                    InventoryDrawer.open(new ClanProfileFrame(frame, viewer, clan));
                }
            });
        }
        if (clan != null && clan.isMember(viewer)) {
            c.setLorePermission("simpleclans.member.profile");
        } else if (clan != null) {
            c.setLorePermission("simpleclans.anyone.profile");
        }
        return c;
    }

    private static MenuManager menus() {
        SimpleClans plugin = SimpleClans.getInstance();
        return plugin == null ? null : plugin.getMenuManager();
    }

    private static String common(String key) {
        MenuManager menuManager = menus();
        return menuManager == null ? key : menuManager.getCommon(key);
    }

    public static SCComponent getBackComponent(@Nullable SCFrame parent, int slot, Player viewer) {
        SCComponent back = new SCComponentImpl(common("back"), null,
                XMaterial.ARROW, slot);
        back.setListener(ClickType.LEFT, () -> InventoryDrawer.open(parent));
        return back;
    }

    public static SCComponent getPanelComponent(int slot) {
        return new SCComponentImpl(" ", null, XMaterial.GRAY_STAINED_GLASS_PANE, slot);
    }

    public static @NotNull SCComponent getPreviousPageComponent(int slot, @Nullable Runnable listener, @NotNull Paginator paginator, @NotNull Player viewer) {
        if (!paginator.hasPreviousPage()) {
            return getPanelComponent(slot);
        }
        SCComponent c = new SCComponentImpl(common("previous-page"), null,
                XMaterial.STONE_BUTTON, slot);
        setOneTimeUseListener(c, listener);
        return c;
    }

    public static @NotNull SCComponent getNextPageComponent(int slot, @Nullable Runnable listener, @NotNull Paginator paginator, @NotNull Player viewer) {
        if (!paginator.hasNextPage()) {
            return getPanelComponent(slot);
        }
        SCComponent c = new SCComponentImpl(common("next-page"), null,
                XMaterial.STONE_BUTTON, slot);
        setOneTimeUseListener(c, listener);
        return c;
    }

    private static void setOneTimeUseListener(SCComponent c, @Nullable Runnable listener) {
        c.setListener(ClickType.LEFT, () -> {
            if (listener != null) {
                listener.run();
            }
            c.setListener(ClickType.LEFT, null);
        });
    }

    public static void setOwningPlayer(@NotNull ItemStack item, @NotNull OfflinePlayer player) {
        PlayerHeadUtils.applyOwner(item, player);
    }
}

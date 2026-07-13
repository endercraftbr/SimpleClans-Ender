package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuContext;
import net.sacredlabyrinth.phaed.simpleclans.utils.CurrencyFormat;
import net.sacredlabyrinth.phaed.simpleclans.utils.NetworkPlayerResolver;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.ECONOMY_INVITE_PRICE;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.ECONOMY_PURCHASE_CLAN_INVITE;

public class InviteFrame extends HybridMenuFrame {

    private static final class InviteTarget {
        private final String name;
        private final UUID uuid;

        private InviteTarget(String name, UUID uuid) {
            this.name = name;
            this.uuid = uuid;
        }
    }

    private final Paginator paginator;
    private final List<InviteTarget> players;

    public InviteFrame(SCFrame parent, Player viewer) {
        super(parent, viewer, "invite", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        ClanManager cm = SimpleClans.getInstance().getClanManager();
        players = new ArrayList<>();
        for (String name : NetworkPlayerResolver.getNetworkOnlineNamesWithoutClan()) {
            UUID uuid = SimpleClans.getInstance().getProxyManager().getNetworkPlayerUuid(name);
            if (uuid == null) {
                Player local = Bukkit.getPlayerExact(name);
                if (local == null) {
                    continue;
                }
                uuid = local.getUniqueId();
            }
            if (cm.getClanByPlayerUniqueId(uuid) == null) {
                players.add(new InviteTarget(name, uuid));
            }
        }
        paginator = new Paginator(Components.LIST_PAGE_SIZE, players.size());
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
        double price = SimpleClans.getInstance().getSettingsManager().is(ECONOMY_PURCHASE_CLAN_INVITE)
                ? SimpleClans.getInstance().getSettingsManager().getDouble(ECONOMY_INVITE_PRICE) : 0;
        String priceText = price == 0 ? menuManager.getCommon("none") : CurrencyFormat.format(price);

        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            int slot = Components.getListSlot(paginator, i);
            InviteTarget target = players.get(i);
            OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(target.uuid);
            MenuContext entryContext = context.copy();
            entryContext.setTargetPlayer(offlinePlayer);
            entryContext.putPlaceholder("player_name", target.name);
            entryContext.putPlaceholder("price", priceText);
            SCComponent component = menuManager.getComponentFactory()
                    .buildTemplate(menu(), "player_entry", slot, this, getViewer(), entryContext);
            if (component != null) {
                add(component);
            }
        }
    }

    private void previousPage() {
        if (paginator.previousPage()) {
            InventoryDrawer.open(this);
        }
    }

    private void nextPage() {
        if (paginator.nextPage()) {
            InventoryDrawer.open(this);
        }
    }
}

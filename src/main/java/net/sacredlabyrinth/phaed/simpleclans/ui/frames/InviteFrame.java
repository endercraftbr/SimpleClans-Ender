package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuContext;
import net.sacredlabyrinth.phaed.simpleclans.utils.CurrencyFormat;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.stream.Collectors;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.ECONOMY_INVITE_PRICE;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.ECONOMY_PURCHASE_CLAN_INVITE;

public class InviteFrame extends HybridMenuFrame {

    private final Paginator paginator;
    private final List<Player> players;

    public InviteFrame(SCFrame parent, Player viewer) {
        super(parent, viewer, "invite", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        ClanManager cm = SimpleClans.getInstance().getClanManager();
        players = SimpleClans.getInstance().getServer().getOnlinePlayers().stream()
                .filter(p -> cm.getClanPlayer(p) == null).collect(Collectors.toList());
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
            Player player = players.get(i);
            OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(player.getUniqueId());
            MenuContext entryContext = context.copy();
            entryContext.setTargetPlayer(offlinePlayer);
            entryContext.putPlaceholder("player_name", player.getName());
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

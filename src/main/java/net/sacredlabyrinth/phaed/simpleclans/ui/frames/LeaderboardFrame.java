package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuContext;
import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import net.sacredlabyrinth.phaed.simpleclans.utils.KDRFormat;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import net.sacredlabyrinth.phaed.simpleclans.utils.RankingNumberResolver;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;

import java.math.BigDecimal;
import java.util.List;

public class LeaderboardFrame extends HybridMenuFrame {

    private final Paginator paginator;
    private final List<ClanPlayer> clanPlayers;
    private final RankingNumberResolver<ClanPlayer, BigDecimal> rankingResolver;

    public LeaderboardFrame(Player viewer, SCFrame parent) {
        super(parent, viewer, "leaderboard", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        SimpleClans plugin = SimpleClans.getInstance();
        clanPlayers = plugin.getClanManager().getAllClanPlayers();
        plugin.getClanManager().sortClanPlayersByKDR(clanPlayers);
        rankingResolver = new RankingNumberResolver<>(clanPlayers, c -> KDRFormat.toBigDecimal(c.getKDR()), false,
                plugin.getSettingsManager().getRankingType());
        paginator = new Paginator(Components.LIST_PAGE_SIZE, this.clanPlayers);
        context.putPlaceholder("total", String.valueOf(clanPlayers.size()));
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            int slot = Components.getListSlot(paginator, i);
            ClanPlayer cp = clanPlayers.get(i);
            OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(cp.getUniqueId());
            MenuContext entryContext = context.copy();
            entryContext.setTargetPlayer(offlinePlayer);
            entryContext.setTargetClanPlayer(cp);
            entryContext.putPlaceholder("position", String.valueOf(rankingResolver.getRankingNumber(cp)));
            entryContext.putPlaceholder("player_name", cp.getName());
            entryContext.putPlaceholder("kdr", KDRFormat.format(cp.getKDR()));
            entryContext.putPlaceholder("kills", String.valueOf(cp.getTotalKills()));
            entryContext.putPlaceholder("deaths", String.valueOf(cp.getDeaths()));
            entryContext.putPlaceholder("clan_line", formatClanLine(cp));
            SCComponent component = menuManager.getComponentFactory()
                    .buildTemplate(menu(), "player_entry", slot, this, getViewer(), entryContext);
            if (component == null) {
                continue;
            }
            component.setListener(ClickType.LEFT,
                    () -> InventoryDrawer.open(new PlayerDetailsFrame(getViewer(), this, offlinePlayer)));
            component.setLorePermission("simpleclans.anyone.leaderboard");
            add(component);
        }
    }

    private void previousPage() {
        if (paginator.previousPage()) {
            updateFrame();
        }
    }

    private void nextPage() {
        if (paginator.nextPage()) {
            updateFrame();
        }
    }

    private void updateFrame() {
        InventoryDrawer.open(this);
    }

    private String formatClanLine(ClanPlayer cp) {
        if (cp.getClan() == null) {
            return menuManager.getCommon("free-agent");
        }
        return ChatUtils.formatClanLine(cp.getClan(), SimpleClans.getInstance().getSettingsManager());
    }
}

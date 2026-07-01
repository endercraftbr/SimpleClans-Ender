package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponentImpl;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.utils.KDRFormat;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import net.sacredlabyrinth.phaed.simpleclans.utils.RankingNumberResolver;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

public class LeaderboardFrame extends SCFrame {

    private final Paginator paginator;
    private final List<ClanPlayer> clanPlayers;
    private final RankingNumberResolver<ClanPlayer, BigDecimal> rankingResolver;

    public LeaderboardFrame(Player viewer, SCFrame parent) {
        super(parent, viewer);

        SimpleClans plugin = SimpleClans.getInstance();
        clanPlayers = plugin.getClanManager().getAllClanPlayers();

        rankingResolver = new RankingNumberResolver<>(clanPlayers, c -> KDRFormat.toBigDecimal(c.getKDR()), false,
                plugin.getSettingsManager().getRankingType());
        paginator = new Paginator(Components.LIST_PAGE_SIZE, this.clanPlayers);
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
			int slot = Components.getListSlot(paginator, i);
            ClanPlayer cp = clanPlayers.get(i);
            SCComponent c = new SCComponentImpl(
                    lang("gui.leaderboard.player.title", getViewer(),
                            rankingResolver.getRankingNumber(cp), cp.getName()),
                    Arrays.asList(
                            cp.getClan() == null ? lang("gui.playerdetails.player.lore.noclan", getViewer())
                                    : lang("gui.playerdetails.player.lore.clan", getViewer(),
                                    cp.getClan().getColorTag(), cp.getClan().getName()),
                            lang("gui.playerdetails.player.lore.kdr", getViewer(), KDRFormat.format(cp.getKDR())),
                            lang("gui.playerdetails.player.lore.last.seen", getViewer(), cp.getLastSeenString(getViewer()))),
                    XMaterial.PLAYER_HEAD, slot);
            OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(cp.getUniqueId());
            Components.setOwningPlayer(c.getItem(), offlinePlayer);
            c.setListener(ClickType.LEFT,
                    () -> InventoryDrawer.open(new PlayerDetailsFrame(getViewer(), this, offlinePlayer)));
            c.setLorePermission("simpleclans.anyone.leaderboard");
            add(c);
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

    @Override
    public @NotNull String getTitle() {
        return lang("gui.leaderboard.title", getViewer(), clanPlayers.size());
    }

    @Override
    public int getSize() {
		return Components.LIST_FRAME_SIZE;
	}

}

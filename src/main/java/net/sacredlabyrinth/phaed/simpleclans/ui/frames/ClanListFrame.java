package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuContext;
import net.sacredlabyrinth.phaed.simpleclans.utils.KDRFormat;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import net.sacredlabyrinth.phaed.simpleclans.utils.RankingNumberResolver;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.SHOW_UNVERIFIED_ON_LIST;

public class ClanListFrame extends HybridMenuFrame {

    private final List<Clan> clans;
    private final Paginator paginator;
    private final RankingNumberResolver<Clan, BigDecimal> rankingResolver;

    public ClanListFrame(SCFrame parent, Player viewer) {
        super(parent, viewer, "clan-list", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        SimpleClans plugin = SimpleClans.getInstance();
        SettingsManager sm = plugin.getSettingsManager();
        clans = plugin.getClanManager().getClans().stream()
                .filter(clan -> clan.isVerified() || sm.is(SHOW_UNVERIFIED_ON_LIST)).collect(Collectors.toList());
        paginator = new Paginator(Components.LIST_PAGE_SIZE, clans);
        plugin.getClanManager().sortClansByKDR(clans);
        rankingResolver = new RankingNumberResolver<>(clans, c -> KDRFormat.toBigDecimal(c.getTotalKDR()), false,
                sm.getRankingType());
        context.putPlaceholder("total", String.valueOf(clans.size()));
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
        for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
            int slot = Components.getListSlot(paginator, i);
            Clan clan = clans.get(i);
            MenuContext entryContext = context.copy();
            entryContext.setClan(clan);
            entryContext.putPlaceholder("tag", clan.getColorTag());
            entryContext.putPlaceholder("name", clan.getName());
            entryContext.putPlaceholder("position", String.valueOf(rankingResolver.getRankingNumber(clan)));
            entryContext.putPlaceholder("kdr", KDRFormat.format(clan.getTotalKDR()));
            entryContext.putPlaceholder("members", String.valueOf(clan.getMembers().size()));
            SCComponent component = menuManager.getComponentFactory()
                    .buildTemplate(menu(), "clan_entry", slot, this, getViewer(), entryContext);
            if (component != null) {
                component.setLorePermission("simpleclans.anyone.list");
                add(component);
            }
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
}

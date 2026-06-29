package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.league.LeaguePeriodType;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponentImpl;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

public class LeagueFrame extends SCFrame {

    public LeagueFrame(SCFrame parent, Player viewer) {
        super(parent, viewer);
    }

    @Override
    public void createComponents() {
        for (int slot = 0; slot < 9; slot++) {
            if (slot == 4) {
                continue;
            }
            add(Components.getPanelComponent(slot));
        }
        add(Components.getBackComponent(getParent(), 4, getViewer()));
        addRanking(11, LeaguePeriodType.MONTHLY, "gui.league.monthly.title", "gui.league.monthly.lore");
        addRanking(15, LeaguePeriodType.SEASON, "gui.league.season.title", "gui.league.season.lore");
        addHistory();
    }

    private void addRanking(int slot, LeaguePeriodType type, String titleKey, String loreKey) {
        SCComponent component = new SCComponentImpl(lang(titleKey, getViewer()),
                Collections.singletonList(lang(loreKey, getViewer())), XMaterial.GOLD_INGOT, slot);
        component.setPermission(ClickType.LEFT, "simpleclans.anyone.league");
        component.setListener(ClickType.LEFT, () -> InventoryDrawer.open(new LeagueRankingFrame(this, getViewer(), type)));
        add(component);
    }

    private void addHistory() {
        SCComponent component = new SCComponentImpl(lang("gui.league.history.title", getViewer()),
                Collections.singletonList(lang("gui.league.history.lore", getViewer())), XMaterial.BOOK, 13);
        component.setPermission(ClickType.LEFT, "simpleclans.anyone.league");
        component.setListener(ClickType.LEFT, () -> InventoryDrawer.open(new LeagueHistoryFrame(this, getViewer())));
        add(component);
    }

    @Override
    public @NotNull String getTitle() {
        return lang("gui.league.title", getViewer());
    }

    @Override
    public int getSize() {
        return 3 * 9;
    }
}

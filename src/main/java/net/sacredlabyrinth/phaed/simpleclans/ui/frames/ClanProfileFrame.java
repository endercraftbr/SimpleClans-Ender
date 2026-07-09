package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ClanProfileFrame extends HybridMenuFrame {

    private final Clan clan;

    public ClanProfileFrame(@Nullable net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame parent,
                            @NotNull Player viewer, @NotNull Clan clan) {
        super(parent, viewer, "clan-profile", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        this.clan = clan;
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
        add(Components.getClanComponent(this, getViewer(), clan, 13, false, "clan-profile"));
        addConfiguredItems();
    }
}

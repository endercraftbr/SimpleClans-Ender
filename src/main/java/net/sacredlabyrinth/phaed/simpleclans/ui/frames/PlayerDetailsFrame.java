package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

public class PlayerDetailsFrame extends HybridMenuFrame {

    private final OfflinePlayer subject;
    private final String subjectName;
    private final Clan clan;

    public PlayerDetailsFrame(Player viewer, net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame parent, OfflinePlayer subject) {
        super(parent, viewer, "player-details", SimpleClans.getInstance().getMenuManager().createViewerContext(viewer));
        this.subject = subject;
        ClanPlayer cp = SimpleClans.getInstance().getClanManager().getCreateClanPlayer(subject.getUniqueId());
        subjectName = cp.getName();
        clan = cp.getClan();
        context.setTargetPlayer(subject);
        context.setTargetClanPlayer(cp);
        context.putPlaceholder("player_name", subjectName);
    }

    @Override
    public void createComponents() {
        int backSlot = getSize() - 5;
        for (int slot = getSize() - 9; slot < getSize(); slot++) {
            if (slot == backSlot) {
                continue;
            }
            add(Components.getPanelComponent(slot));
        }
        add(Components.getBackComponent(getParent(), backSlot, getViewer()));
        add(Components.getPlayerComponent(this, getViewer(), subject, 13, false));

        if (isSameClan()) {
            context.setClan(clan);
            addConfiguredItems();
        }
    }

    @Override
    public int getSize() {
        return isSameClan() ? 54 : 27;
    }

    private boolean isSameClan() {
        return clan != null && clan.isMember(getViewer().getUniqueId());
    }
}

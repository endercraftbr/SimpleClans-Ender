package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.RankPermission;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponentImpl;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.frames.staff.PlayerDetailsFrame;
import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.List;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

public class RosterFrame extends SCFrame {

	private final Clan subject;
	private final boolean staff;
	private final List<ClanPlayer> allMembers;
	private final Paginator paginator;

	public RosterFrame(Player viewer, SCFrame parent, Clan subject) {
		this(viewer, parent, subject, false);
	}

	public RosterFrame(Player viewer, SCFrame parent, Clan subject, boolean staff) {
		super(parent, viewer);
		this.subject = subject;
		this.staff = staff;

		allMembers = subject.getLeaders();
		allMembers.addAll(subject.getNonLeaders());
		paginator = new Paginator(Components.LIST_PAGE_SIZE, allMembers.size());
	}

	@Override
	public void createComponents() {
		Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());

		if (!staff) {
			SCComponent invite = new SCComponentImpl(lang("gui.roster.invite.title", getViewer()),
					Collections.singletonList(lang("gui.roster.invite.lore", getViewer())), XMaterial.LIME_WOOL, 44);
			invite.setListener(ClickType.LEFT, () -> InventoryDrawer.open(new InviteFrame(this, getViewer())));
			invite.setPermission(ClickType.LEFT, RankPermission.INVITE);
			add(invite);
		}

		for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
			int slot = Components.getListSlot(paginator, i);
			ClanPlayer cp = allMembers.get(i);
			SCComponent playerComponent = Components.getPlayerComponent(this, getViewer(), cp, slot,
					true);
			if (staff) {
				playerComponent.setListener(ClickType.LEFT, () -> InventoryDrawer.open(
						new PlayerDetailsFrame(getViewer(), this, Bukkit.getOfflinePlayer(cp.getUniqueId()))));
			}
			add(playerComponent);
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
		return lang("gui.roster.title", getViewer(), ChatUtils.stripColors(subject.getColorTag()));
	}

	@Override
	public int getSize() {
		return Components.LIST_FRAME_SIZE;
	}

}

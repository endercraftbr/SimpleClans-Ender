package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.RankPermission;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.*;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

public class AddRivalFrame extends SCFrame {

	private final List<Clan> notRivals;
	private final Paginator paginator;

	public AddRivalFrame(SCFrame parent, Player viewer, Clan subject) {
		super(parent, viewer);
		SimpleClans plugin = SimpleClans.getInstance();
		notRivals = plugin.getClanManager().getClans().stream()
				.filter(c -> !c.equals(subject) && !c.isRival(subject.getTag()) && !c.isAlly(subject.getTag()))
				.collect(Collectors.toList());
		paginator = new Paginator(Components.LIST_PAGE_SIZE, notRivals.size());
	}

	@Override
	public void createComponents() {
		Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
		for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {

			int slot = Components.getListSlot(paginator, i);
			Clan notRival = notRivals.get(i);
			SCComponent c = new SCComponentImpl(
					lang("gui.clanlist.clan.title",getViewer(), notRival.getColorTag(), notRival.getName()),
					Collections.singletonList(lang("gui.add.rival.clan.lore", getViewer())), XMaterial.RED_BANNER,
					slot);

			c.setListener(ClickType.LEFT, () -> InventoryController.runSubcommand(getViewer(),
					"rival add", false, notRival.getTag()));
			c.setConfirmationRequired(ClickType.LEFT);
			c.setPermission(ClickType.LEFT, RankPermission.RIVAL_ADD);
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
		return lang("gui.add.rival.title",getViewer());
	}

	@Override
	public int getSize() {
		return Components.LIST_FRAME_SIZE;
	}
}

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

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

public class RivalsFrame extends SCFrame {
	private final SimpleClans plugin = SimpleClans.getInstance();
	private final Paginator paginator;
	private final Clan subject;
	private final List<String> rivals;

	public RivalsFrame(Player viewer, SCFrame parent, Clan subject) {
		super(parent, viewer);
		this.subject = subject;
		rivals = subject.getRivals();
		paginator = new Paginator(Components.LIST_PAGE_SIZE, rivals);
	}

	@Override
	public void createComponents() {

		Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());

		SCComponent add = new SCComponentImpl(lang("gui.rivals.add.title",getViewer()), null, XMaterial.RED_WOOL, 42);
		add.setVerifiedOnly(ClickType.LEFT);
		add.setListener(ClickType.LEFT, () -> InventoryDrawer.open(new AddRivalFrame(this, getViewer(), subject)));
		add.setPermission(ClickType.LEFT, RankPermission.RIVAL_ADD);
		add(add);

		for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {

			int slot = Components.getListSlot(paginator, i);
			Clan clan = plugin.getClanManager().getClan(rivals.get(i));
			if (clan == null)
				continue;
			SCComponent c = new SCComponentImpl(
					lang("gui.clanlist.clan.title",getViewer(), clan.getColorTag(), clan.getName()),
					Collections.singletonList(lang("gui.rivals.clan.lore",getViewer())), XMaterial.RED_BANNER, slot	);
			c.setListener(ClickType.RIGHT, () -> InventoryController.runSubcommand(getViewer(),
					"rival remove", false, clan.getTag()));
			c.setPermission(ClickType.RIGHT, RankPermission.RIVAL_REMOVE);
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
		return lang("gui.rivals.title",getViewer());
	}

	@Override
	public int getSize() {
		return Components.LIST_FRAME_SIZE;
	}
}

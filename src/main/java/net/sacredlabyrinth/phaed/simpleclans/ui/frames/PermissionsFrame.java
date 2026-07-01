package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.Rank;
import net.sacredlabyrinth.phaed.simpleclans.ui.*;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

public class PermissionsFrame extends SCFrame {
	private final Rank rank;
	private final Paginator paginator;
	private final String[] permissions;

	public PermissionsFrame(SCFrame parent, Player viewer, Rank rank) {
		super(parent, viewer);
		this.rank = rank;
		permissions = rank.getPermissions().toArray(new String[0]);
		paginator = new Paginator(Components.LIST_PAGE_SIZE, permissions.length);
	}

	@Override
	public void createComponents() {
		Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());

		SCComponent add = new SCComponentImpl(lang("gui.permissions.add.title",getViewer()), null, XMaterial.WHITE_WOOL,
				42);
		add.setListener(ClickType.LEFT, () -> InventoryDrawer.open(new AddPermissionFrame(this, getViewer(), rank)));
		add.setPermission(ClickType.LEFT, "simpleclans.leader.rank.permissions.add");
		add(add);

		for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {

			int slot = Components.getListSlot(paginator, i);
			String permission = permissions[i];

			SCComponent c = new SCComponentImpl(lang("gui.permissions.permission.title",getViewer(), permission),
					Collections.singletonList(lang("gui.permissions.permission.lore",getViewer())), XMaterial.PAPER, slot);
			c.setListener(ClickType.RIGHT, () -> InventoryController.runSubcommand(getViewer(),
					"rank permissions remove", true, rank.getName(), permission));
			c.setPermission(ClickType.RIGHT, "simpleclans.leader.rank.permissions.remove");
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
		return lang("gui.permissions.title",getViewer(), rank.getName());
	}

	@Override
	public int getSize() {
		return Components.LIST_FRAME_SIZE;
	}

}

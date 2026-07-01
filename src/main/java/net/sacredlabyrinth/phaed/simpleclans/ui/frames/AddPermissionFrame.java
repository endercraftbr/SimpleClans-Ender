package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.Helper;
import net.sacredlabyrinth.phaed.simpleclans.Rank;
import net.sacredlabyrinth.phaed.simpleclans.ui.*;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Collections;
import java.util.Set;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

public class AddPermissionFrame extends SCFrame {
	private final String[] availablePermissions;
	private final Paginator paginator;
	private final Rank rank;

	public AddPermissionFrame(SCFrame parent, Player viewer, Rank rank) {
		super(parent, viewer);
		this.rank = rank;
		Set<String> rankPerms = rank.getPermissions();
		availablePermissions = Arrays.stream(Helper.fromPermissionArray()).filter(p -> !rankPerms.contains(p))
				.toArray(String[]::new);
		paginator = new Paginator(Components.LIST_PAGE_SIZE, availablePermissions.length);
	}

	@Override
	public void createComponents() {
		Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
		for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {

			int slot = Components.getListSlot(paginator, i);
			String permission = availablePermissions[i];

			SCComponent c = new SCComponentImpl(
					lang("gui.add.permission.permission.title",getViewer(), permission),
					Collections.singletonList(lang("gui.add.permission.permission.lore",getViewer())),
					XMaterial.PAPER, slot);
			c.setListener(ClickType.LEFT, () -> InventoryController.runSubcommand(getViewer(),
					"rank permissions add", true, rank.getName(), permission));
			c.setPermission(ClickType.LEFT, "simpleclans.leader.rank.permissions.add");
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
		return lang("gui.add.permission.title",getViewer());
	}

	@Override
	public int getSize() {
		return Components.LIST_FRAME_SIZE;
	}

}

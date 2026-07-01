package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.RankPermission;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponentImpl;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import net.sacredlabyrinth.phaed.simpleclans.utils.VanishUtils;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

public class CoordsFrame extends SCFrame {

	private final List<ClanPlayer> allMembers;
	private final Paginator paginator;

	public CoordsFrame(Player viewer, SCFrame parent, Clan subject) {
		super(parent, viewer);
		allMembers = VanishUtils.getNonVanished(getViewer(), subject);
		allMembers.sort((cp1, cp2) -> Boolean.compare(cp1.isLeader(), cp2.isLeader()));

		paginator = new Paginator(Components.LIST_PAGE_SIZE, allMembers);
	}

	@Override
	public void createComponents() {
		Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());
		for (int i = paginator.getMinIndex(); paginator.isValidIndex(i); i++) {
			int slot = Components.getListSlot(paginator, i);
			ClanPlayer cp = allMembers.get(i);
			Location cpLoc = Objects.requireNonNull(cp.toPlayer()).getLocation();
			int distance = (int) Math.ceil(cpLoc.toVector().distance(getViewer().getLocation().toVector()));

			SCComponent c = new SCComponentImpl(lang("gui.playerdetails.player.title",getViewer(), cp.getName()),
					Arrays.asList(lang("gui.coords.player.lore.distance",getViewer(), distance),
							lang("gui.coords.player.lore.coords",getViewer(), cpLoc.getBlockX(),
									cpLoc.getBlockY(), cpLoc.getBlockZ()),
							lang("gui.coords.player.lore.world",getViewer(), Objects.requireNonNull(cpLoc.getWorld()).getName())),
					XMaterial.PLAYER_HEAD, slot);
			OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(cp.getUniqueId());
			Components.setOwningPlayer(c.getItem(), offlinePlayer);
			c.setListener(ClickType.LEFT, () -> InventoryDrawer.open(new PlayerDetailsFrame(getViewer(), this, offlinePlayer)));
			c.setLorePermission(RankPermission.COORDS);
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
	@NotNull
	public String getTitle() {
		return lang("gui.coords.title",getViewer());
	}

	@Override
	public int getSize() {
		return Components.LIST_FRAME_SIZE;
	}
}

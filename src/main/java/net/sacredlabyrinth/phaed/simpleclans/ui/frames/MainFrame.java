package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import com.cryptomorin.xseries.XMaterial;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.ui.*;
import net.sacredlabyrinth.phaed.simpleclans.ui.frames.staff.StaffFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Arrays;
import java.util.Collections;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.*;

public class MainFrame extends SCFrame {

	private final SimpleClans plugin = SimpleClans.getInstance();

	public MainFrame(Player viewer) {
		super(null, viewer);
	}

	@Override
	public void createComponents() {
		ClanPlayer cp = plugin.getClanManager().getCreateClanPlayer(getViewer().getUniqueId());
		Clan clan = cp.getClan();

		if (clan == null) {
			addCreateClan();
			addPendingInvites();
		} else {
			addMyClan(clan);
			addRoster(clan);
			addLeaderboard();
			addClanList();
			addLeague();
			addOtherCommands();
		}

		addStaff();
		addLanguageSelector();
	}

	private void addOtherCommands() {
		SCComponent otherCommands = new SCComponentImpl(lang("gui.main.other.commands.title",getViewer()),
				Collections.singletonList(lang("gui.main.other.commands.lore",getViewer())), XMaterial.BOOK, 16);
		otherCommands.setListener(ClickType.LEFT, () -> InventoryController.runSubcommand(getViewer(), "help", false));
		add(otherCommands);
	}

	private void addCreateClan() {
		SCComponent create = new SCComponentImpl(lang("gui.main.create.clan.title", getViewer()),
				Collections.singletonList(lang("gui.main.create.clan.lore", getViewer())), XMaterial.BOOK, 12);
		create.setPermission(ClickType.LEFT, "simpleclans.leader.create");
		create.setListener(ClickType.LEFT, () -> InventoryController.runSubcommand(getViewer(), "create", false));
		add(create);
	}

	private void addPendingInvites() {
		SCComponent invites = new SCComponentImpl(lang("gui.main.pending.invites.title", getViewer()),
				Collections.singletonList(lang("gui.main.pending.invites.lore", getViewer())), XMaterial.PAPER, 14);
		invites.setListener(ClickType.LEFT, () -> InventoryDrawer.open(new PendingInvitesFrame(this, getViewer())));
		add(invites);
	}

	private void addMyClan(@NotNull Clan clan) {
		ItemStack banner = clan.getBanner() != null ? clan.getBanner() : XMaterial.BLACK_BANNER.parseItem();
		SCComponent myClan = new SCComponentImpl.Builder(banner)
				.withDisplayName(lang("gui.main.my.clan.title", getViewer()))
				.withLore(Collections.singletonList(lang("gui.main.my.clan.lore", getViewer())))
				.withSlot(10)
				.build();
		myClan.setListener(ClickType.LEFT, () -> InventoryDrawer.open(new ClanDetailsFrame(this, getViewer(), clan)));
		myClan.setPermission(ClickType.LEFT, "simpleclans.member.profile");
		add(myClan);
	}

	private void addRoster(@NotNull Clan clan) {
		SCComponent roster = new SCComponentImpl(lang("gui.main.roster.title", getViewer()),
				Collections.singletonList(lang("gui.main.roster.lore", getViewer())), XMaterial.PLAYER_HEAD, 11);
		roster.setListener(ClickType.LEFT, () -> InventoryDrawer.open(new RosterFrame(getViewer(), this, clan)));
		roster.setPermission(ClickType.LEFT, "simpleclans.member.roster");
		add(roster);
	}

	private void addLeague() {
		SCComponent league = new SCComponentImpl(lang("gui.main.league.title", getViewer()),
				Collections.singletonList(lang("gui.main.league.lore", getViewer())), XMaterial.EMERALD, 15);
		league.setListener(ClickType.LEFT, () -> InventoryDrawer.open(new LeagueFrame(this, getViewer())));
		league.setPermission(ClickType.LEFT, "simpleclans.anyone.league");
		add(league);
	}

	private void addStaff() {
		if (plugin.getPermissionsManager().has(getViewer(), "simpleclans.mod.staffgui")) {
			SCComponent staff = new SCComponentImpl.Builder(XMaterial.COMMAND_BLOCK).withSlot(26).withDisplayName(
					lang("gui.main.staff.title", getViewer())).withLore(Collections.singletonList(lang("gui.main.staff.lore", getViewer()))).build();
			staff.setPermission(ClickType.LEFT, "simpleclans.mod.staffgui");
			staff.setListener(ClickType.LEFT, () -> InventoryDrawer.open(new StaffFrame(this, getViewer())));
			add(staff);
		}
	}

	private void addLeaderboard() {
		SCComponent leaderboard = new SCComponentImpl(lang("gui.main.leaderboard.title",getViewer()),
				Collections.singletonList(lang("gui.main.leaderboard.lore",getViewer())), XMaterial.PAINTING, 12);
		leaderboard.setListener(ClickType.LEFT, () -> InventoryDrawer.open(new LeaderboardFrame(getViewer(), this)));
		leaderboard.setPermission(ClickType.LEFT, "simpleclans.anyone.leaderboard");
		add(leaderboard);
	}

	private void addClanList() {
		SCComponent clanList = new SCComponentImpl(lang("gui.main.clan.list.title", getViewer()),
				Collections.singletonList(lang("gui.main.clan.list.lore", getViewer())), XMaterial.PURPLE_BANNER,
				14);
		clanList.setListener(ClickType.LEFT, () -> InventoryDrawer.open(new ClanListFrame(this, getViewer())));
		clanList.setPermission(ClickType.LEFT, "simpleclans.anyone.list");
		add(clanList);
	}

	private void addLanguageSelector() {
		if (plugin.getSettingsManager().is(LANGUAGE_SELECTOR)) {
			SCComponent language = new SCComponentImpl.Builder(XMaterial.MAP)
					.withDisplayName(lang("gui.main.languageselector.title", getViewer()))
					.withSlot(7).withLore(Arrays.asList(lang("gui.main.languageselector.lore.left.click", getViewer())
					, lang("gui.main.languageselector.lore.right.click", getViewer()))).build();
			language.setListener(ClickType.LEFT, () -> InventoryDrawer.open(new LanguageSelectorFrame(this, getViewer())));
			language.setListener(ClickType.RIGHT, () -> {
				getViewer().sendMessage(lang("click.to.help.translating", getViewer(),
						"https://crowdin.com/project/simpleclans"));
				getViewer().closeInventory();
			});
			add(language);
		}
	}

	@Override
	public @NotNull String getTitle() {
		return lang("gui.main.title", getViewer(), plugin.getSettingsManager().getColored(SERVER_NAME));
	}

	@Override
	public int getSize() {
		return 3 * 9;
	}

}

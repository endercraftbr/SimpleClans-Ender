package net.sacredlabyrinth.phaed.simpleclans;

import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 
 * @author RoinujNosde
 *
 */
public enum RankPermission {

	ALLY_ADD("simpleclans.leader.ally", PermissionLevel.LEADER, Category.DIPLOMACY),
	ALLY_CHAT("simpleclans.member.ally", PermissionLevel.TRUSTED, Category.DIPLOMACY),
	ALLY_REMOVE("simpleclans.leader.ally", PermissionLevel.LEADER, Category.DIPLOMACY),
	BANK_BALANCE("simpleclans.member.bank", PermissionLevel.TRUSTED, Category.BANK),
	BANK_DEPOSIT("simpleclans.member.bank", PermissionLevel.LEADER, Category.BANK),
	BANK_WITHDRAW("simpleclans.member.bank", PermissionLevel.LEADER, Category.BANK),
	BB_ADD("simpleclans.member.bb-add", PermissionLevel.TRUSTED, Category.ADMINISTRATION),
	BB_CLEAR("simpleclans.leader.bb-clear", PermissionLevel.LEADER, Category.ADMINISTRATION),
	COORDS("simpleclans.member.coords", PermissionLevel.TRUSTED, Category.INFO),
	FEE_ENABLE("simpleclans.leader.fee", PermissionLevel.LEADER, Category.ADMINISTRATION),
	FEE_SET("simpleclans.leader.fee", PermissionLevel.LEADER, Category.ADMINISTRATION),
	FEE_BYPASS("", PermissionLevel.LEADER, Category.ADMINISTRATION),
	REGROUP_HOME("simpleclans.leader.regroup.home", PermissionLevel.LEADER, Category.HOME),
	REGROUP_ME("simpleclans.leader.regroup.me", PermissionLevel.LEADER, Category.HOME),
	HOME_SET("simpleclans.leader.home-set", PermissionLevel.LEADER, Category.HOME),
	HOME_TP("simpleclans.member.home", PermissionLevel.TRUSTED, Category.HOME),
	INVITE("simpleclans.leader.invite", PermissionLevel.LEADER, Category.MODERATION),
	KICK("simpleclans.leader.kick", PermissionLevel.LEADER, Category.MODERATION),
	MODTAG("simpleclans.leader.modtag", PermissionLevel.LEADER, Category.ADMINISTRATION),
	RANK_DISPLAYNAME("simpleclans.leader.rank.setdisplayname", PermissionLevel.LEADER, Category.ADMINISTRATION),
	RANK_LIST("simpleclans.leader.rank.list", PermissionLevel.LEADER, Category.ADMINISTRATION),
	RIVAL_ADD("simpleclans.leader.rival", PermissionLevel.LEADER, Category.DIPLOMACY),
	RIVAL_REMOVE("simpleclans.leader.rival", PermissionLevel.LEADER, Category.DIPLOMACY),
	WAR_END("simpleclans.leader.war", PermissionLevel.LEADER, Category.DIPLOMACY),
	WAR_START("simpleclans.leader.war", PermissionLevel.LEADER, Category.DIPLOMACY),
	STATS("simpleclans.member.stats", PermissionLevel.TRUSTED, Category.INFO),
	VITALS("simpleclans.member.vitals", PermissionLevel.TRUSTED, Category.INFO),
	KILLS("simpleclans.member.kills", PermissionLevel.TRUSTED, Category.INFO),
	DESCRIPTION("simpleclans.leader.description", PermissionLevel.LEADER, Category.ADMINISTRATION),
	MOSTKILLED("simpleclans.mod.mostkilled", PermissionLevel.TRUSTED, Category.INFO),
	FRIENDLYFIRE("simpleclans.leader.ff", PermissionLevel.LEADER, Category.ADMINISTRATION),
	SETBANNER("simpleclans.leader.setbanner", PermissionLevel.LEADER, Category.ADMINISTRATION);

	public enum Category {
		BANK("bank"),
		DIPLOMACY("diplomacy"),
		HOME("home"),
		MODERATION("moderation"),
		ADMINISTRATION("administration"),
		INFO("info");

		private final String configId;

		Category(@NotNull String configId) {
			this.configId = configId;
		}

		@NotNull
		public String getConfigId() {
			return configId;
		}
	}

	private final String bukkitPermission;
	private final PermissionLevel permissionLevel;
	private final Category defaultCategory;

	RankPermission(String bukkitPermission, PermissionLevel permissionLevel, Category defaultCategory) {
		this.bukkitPermission = bukkitPermission;
		this.permissionLevel = permissionLevel;
		this.defaultCategory = defaultCategory;
	}

	/**
	 *
	 * @return the Bukkit equivalent to this rank permission
	 */
	public String getBukkitPermission() {
		return bukkitPermission;
	}

	/**
	 * 
	 * @return the PermissionLevel
	 *
	 */
	public PermissionLevel getPermissionLevel() {
		return permissionLevel;
	}

	@NotNull
	public Category getDefaultCategory() {
		return defaultCategory;
	}

	@Override
	public String toString() {
		return super.toString().replace("_", ".").toLowerCase();
	}

	@Nullable
	public static RankPermission fromId(@Nullable String permissionId) {
		if (permissionId == null) {
			return null;
		}
		for (RankPermission permission : values()) {
			if (permission.toString().equalsIgnoreCase(permissionId)) {
				return permission;
			}
		}
		return null;
	}

	/**
	 * 
	 * @param permission the permission
	 * @return true if this is a valid rank permission
	 */
	@Contract("null -> false")
	public static boolean isValid(@Nullable String permission) {
		return fromId(permission) != null;
	}
}

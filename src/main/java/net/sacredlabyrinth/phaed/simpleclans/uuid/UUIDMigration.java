package net.sacredlabyrinth.phaed.simpleclans.uuid;

import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 *
 * @author NeT32
 */
public class UUIDMigration {

	private UUIDMigration() {}
	
    public static boolean canReturnUUID() {
        try {
            Bukkit.class.getDeclaredMethod("getPlayer", UUID.class);
            return true;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    @Deprecated
    public static UUID getForcedPlayerUUID(String playerName) {
        return resolvePlayerUuid(playerName);
    }

    @Nullable
    public static UUID resolvePlayerUuid(String playerName) {
        Player player = Bukkit.getPlayerExact(playerName);

        if (player != null) {
            return player.getUniqueId();
        }

        for (ClanPlayer cp : SimpleClans.getInstance().getClanManager().getAllClanPlayers()) {
            if (cp.getName().equalsIgnoreCase(playerName)) {
                return cp.getUniqueId();
            }
        }

        @SuppressWarnings("deprecation")
        OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(playerName);
        if (offlinePlayer.hasPlayedBefore() || offlinePlayer.isOnline()) {
            return offlinePlayer.getUniqueId();
        }
        return null;
    }

}

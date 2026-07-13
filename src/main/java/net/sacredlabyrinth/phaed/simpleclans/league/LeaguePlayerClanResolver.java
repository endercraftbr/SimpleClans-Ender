package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.StorageManager;
import net.sacredlabyrinth.phaed.simpleclans.utils.NetworkPlayerResolver;
import net.sacredlabyrinth.phaed.simpleclans.uuid.UUIDMigration;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class LeaguePlayerClanResolver {

    private LeaguePlayerClanResolver() {
    }

    /**
     * Resolves a clan player by name, including offline members loaded in memory,
     * network-online players, and a database fallback when needed.
     */
    public static @Nullable ClanPlayer resolveClanPlayer(@NotNull ClanManager clanManager,
                                                         @Nullable StorageManager storage,
                                                         @NotNull String playerName) {
        ClanPlayer cp = resolveFromMemory(clanManager, playerName);
        if (cp != null) {
            return cp;
        }

        cp = NetworkPlayerResolver.resolveClanPlayer(playerName);
        if (cp != null) {
            return cp;
        }

        if (storage == null) {
            return null;
        }

        UUID uuid = UUIDMigration.getForcedPlayerUUID(playerName);
        if (uuid == null) {
            return null;
        }

        cp = storage.retrieveOneClanPlayer(uuid);
        if (cp != null) {
            clanManager.importClanPlayer(cp);
        }
        return cp;
    }

    static @Nullable ClanPlayer resolveFromMemory(@NotNull ClanManager clanManager,
                                                  @NotNull String playerName) {
        ClanPlayer cp = clanManager.getClanPlayer(playerName);
        if (cp != null) {
            return cp;
        }
        return clanManager.getAnyClanPlayer(playerName);
    }
}

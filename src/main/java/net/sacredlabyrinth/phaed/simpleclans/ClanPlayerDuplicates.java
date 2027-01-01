package net.sacredlabyrinth.phaed.simpleclans;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Decides which ClanPlayer record is the real player when the same name was stored more than once.
 * Offline-mode UUIDs created from a name must not keep a clan slot after the real UUID exists.
 */
public final class ClanPlayerDuplicates {

    private ClanPlayerDuplicates() {
    }

    public static @NotNull UUID offlineUuid(@NotNull String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    public static boolean isGhostDisplayName(@Nullable String name) {
        if (name == null || name.isEmpty()) {
            return false;
        }
        if (name.indexOf('-') >= 0) {
            return true;
        }
        try {
            UUID.fromString(name);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    public static @Nullable ClanPlayer chooseCanonical(@NotNull List<ClanPlayer> sameName, @Nullable UUID preferredUuid) {
        if (sameName.isEmpty()) {
            return null;
        }
        if (preferredUuid != null) {
            for (ClanPlayer cp : sameName) {
                if (preferredUuid.equals(cp.getUniqueId())) {
                    return cp;
                }
            }
        }
        List<ClanPlayer> onlineUuids = new ArrayList<>();
        for (ClanPlayer cp : sameName) {
            if (cp.getUniqueId() != null && cp.getUniqueId().version() == 4) {
                onlineUuids.add(cp);
            }
        }
        if (onlineUuids.size() == 1) {
            return onlineUuids.get(0);
        }
        if (onlineUuids.size() > 1) {
            return latestSeen(onlineUuids);
        }
        String name = sameName.get(0).getName();
        if (name != null) {
            UUID offline = offlineUuid(name);
            for (ClanPlayer cp : sameName) {
                if (offline.equals(cp.getUniqueId())) {
                    return cp;
                }
            }
        }
        return latestSeen(sameName);
    }

    public static @NotNull List<ClanPlayer> toRetire(@NotNull List<ClanPlayer> sameName, @Nullable UUID preferredUuid) {
        ClanPlayer canonical = chooseCanonical(sameName, preferredUuid);
        if (canonical == null) {
            return Collections.emptyList();
        }
        List<ClanPlayer> retired = new ArrayList<>();
        for (ClanPlayer cp : sameName) {
            if (cp != canonical) {
                retired.add(cp);
            }
        }
        return retired;
    }

    /**
     * Kick and other clan commands must hit the ficha that is actually in the issuer's clan,
     * not whichever same-name record happens to be stored first.
     */
    public static @Nullable ClanPlayer selectForCommand(@NotNull List<ClanPlayer> matches, @Nullable Clan preferClan) {
        if (matches.isEmpty()) {
            return null;
        }
        if (preferClan != null) {
            for (ClanPlayer cp : matches) {
                if (cp.getUniqueId() != null && preferClan.isMember(cp.getUniqueId())) {
                    return cp;
                }
            }
            for (ClanPlayer cp : matches) {
                if (preferClan.equals(cp.getClan())) {
                    return cp;
                }
            }
        }
        return chooseCanonical(matches, null);
    }

    public static @NotNull List<ClanPlayer> ghostNamedRecords(@NotNull List<ClanPlayer> players) {
        List<ClanPlayer> ghosts = new ArrayList<>();
        for (ClanPlayer cp : players) {
            if (isGhostDisplayName(cp.getName())) {
                ghosts.add(cp);
            }
        }
        return ghosts;
    }

    public static void mergeStats(@NotNull ClanPlayer canonical, @NotNull ClanPlayer duplicate) {
        canonical.setDeaths(Math.max(canonical.getDeaths(), duplicate.getDeaths()));
        canonical.setNeutralKills(Math.max(canonical.getNeutralKills(), duplicate.getNeutralKills()));
        canonical.setRivalKills(Math.max(canonical.getRivalKills(), duplicate.getRivalKills()));
        canonical.setCivilianKills(Math.max(canonical.getCivilianKills(), duplicate.getCivilianKills()));
        canonical.setAllyKills(Math.max(canonical.getAllyKills(), duplicate.getAllyKills()));
        // A join date only describes a membership, so time spent in another clan must not carry over
        Clan clan = canonical.getClan();
        if (clan != null && clan.equals(duplicate.getClan())) {
            canonical.setJoinDate(Math.min(canonical.getJoinDate(), duplicate.getJoinDate()));
        }
        if (duplicate.getLastSeen() > canonical.getLastSeen()) {
            canonical.setLastSeen(duplicate.getLastSeen());
        }
        if (canonical.getRankId().isEmpty() && !duplicate.getRankId().isEmpty()) {
            canonical.setRank(duplicate.getRankId());
        }
        if (duplicate.isTrusted() && !canonical.isLeader()) {
            canonical.setTrusted(true);
        }
        for (String past : duplicate.getPastClans()) {
            canonical.addPastClan(past);
        }
    }

    /**
     * The earliest join date among the records of the given clan. A legacy date (0) is the oldest.
     */
    public static long joinDateIn(@NotNull List<ClanPlayer> sameName, @NotNull Clan clan) {
        return sameName.stream()
                .filter(cp -> clan.equals(cp.getClan()))
                .mapToLong(ClanPlayer::getJoinDate)
                .min()
                .orElse(0);
    }

    private static @NotNull ClanPlayer latestSeen(@NotNull List<ClanPlayer> players) {
        ClanPlayer best = players.get(0);
        for (int i = 1; i < players.size(); i++) {
            ClanPlayer cp = players.get(i);
            if (cp.getLastSeen() > best.getLastSeen()) {
                best = cp;
            }
        }
        return best;
    }
}

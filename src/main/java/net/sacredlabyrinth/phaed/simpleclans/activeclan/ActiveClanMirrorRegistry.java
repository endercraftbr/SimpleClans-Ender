package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.MirrorClanFactory;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanMemberSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateSnapshot;
import org.jetbrains.annotations.NotNull;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service-facing wrapper around {@link ClanManager}'s read-only mirror operations. This is the
 * preferred entry point for the {@code events} runtime: it materializes mirrors from remote
 * {@link LeagueClanRef}s, refreshes their snapshots, and manages the ephemeral online membership
 * that keeps a mirror alive.
 *
 * <p>All calls must run on the Bukkit main thread; remote I/O happens elsewhere.
 */
public final class ActiveClanMirrorRegistry {

    private final ClanManager clanManager;
    private final Map<String, MirrorReadiness> readinessByIdentity = new ConcurrentHashMap<>();

    public ActiveClanMirrorRegistry(@NotNull ClanManager clanManager) {
        this.clanManager = Objects.requireNonNull(clanManager, "clanManager");
    }

    /**
     * Returns the materialized active clan ref for {@code playerUuid}, if any.
     * Synchronous lookup only — never schedules I/O.
     */
    public Optional<LeagueClanRef> findActiveClan(@NotNull UUID playerUuid) {
        ClanPlayer cp = clanManager.getMirrorPlayer(Objects.requireNonNull(playerUuid, "playerUuid"));
        if (cp == null || cp.getClan() == null) {
            return Optional.empty();
        }
        return cp.getClan().getLeagueClanRef();
    }

    public Optional<LeagueClanRef> findObservedClan(@NotNull String groupId, long clanId) {
        Clan clan = clanManager.getMirrorByIdentity(groupId, clanId);
        if (clan == null) {
            return Optional.empty();
        }
        return clan.getLeagueClanRef();
    }

    /**
     * Materializes (or reuses and refreshes) the mirror for the given composite identity.
     */
    public Clan materialize(@NotNull LeagueClanRef ref) {
        return clanManager.getOrCreateMirror(Objects.requireNonNull(ref, "ref"));
    }

    /**
     * Attaches an online player to the mirror identified by {@code ref}, returning the ephemeral
     * {@link ClanPlayer} bound to it.
     */
    public ClanPlayer attach(@NotNull UUID playerUuid, @NotNull LeagueClanRef ref) {
        Objects.requireNonNull(playerUuid, "playerUuid");
        Objects.requireNonNull(ref, "ref");
        return clanManager.attachMirrorPlayer(playerUuid, ref);
    }

    /**
     * Detaches an online player; the mirror is torn down when its last player leaves.
     */
    public void detach(@NotNull UUID playerUuid) {
        clanManager.detachMirrorPlayer(Objects.requireNonNull(playerUuid, "playerUuid"));
    }

    public void replaceSnapshot(@NotNull String groupId, @NotNull ClanStateSnapshot snapshot) {
        Objects.requireNonNull(groupId, "groupId");
        Objects.requireNonNull(snapshot, "snapshot");
        LeagueClanRef ref = new LeagueClanRef(groupId, snapshot.getClanId(), snapshot.getColorTag(), snapshot.getName());
        Clan mirror = clanManager.getOrCreateMirror(ref);
        MirrorClanFactory.replaceFromSnapshot(mirror, ref, snapshot, uuid -> {
            ClanPlayer player = new ClanPlayer(uuid);
            return player;
        });
        readinessByIdentity.put(identityKey(groupId, snapshot.getClanId()),
                new MirrorReadiness(true, snapshot.getStateVersion(), 0L));
    }

    public void markUnreadable(@NotNull String groupId, long clanId, long fencedVersion) {
        readinessByIdentity.compute(identityKey(groupId, clanId), (key, current) -> {
            long applied = current == null ? 0L : current.appliedVersion;
            return new MirrorReadiness(false, applied, fencedVersion);
        });
    }

    public boolean markReadable(@NotNull String groupId, long clanId, long releasedVersion) {
        String key = identityKey(groupId, clanId);
        MirrorReadiness current = readinessByIdentity.get(key);
        if (current == null) {
            readinessByIdentity.put(key, new MirrorReadiness(true, releasedVersion, 0L));
            return true;
        }
        if (current.appliedVersion < releasedVersion) {
            return false;
        }
        readinessByIdentity.put(key, new MirrorReadiness(true, current.appliedVersion, 0L));
        return true;
    }

    public boolean isReadable(@NotNull String groupId, long clanId) {
        MirrorReadiness readiness = readinessByIdentity.get(identityKey(groupId, clanId));
        return readiness == null || readiness.readable;
    }

    /**
     * Removes every materialized mirror and detaches all mirror players.
     */
    public void clear() {
        readinessByIdentity.clear();
        clanManager.clearMirrors();
    }

    private static String identityKey(String groupId, long clanId) {
        return groupId + ":" + clanId;
    }

    private static final class MirrorReadiness {
        private final boolean readable;
        private final long appliedVersion;
        private final long fencedVersion;

        private MirrorReadiness(boolean readable, long appliedVersion, long fencedVersion) {
            this.readable = readable;
            this.appliedVersion = appliedVersion;
            this.fencedVersion = fencedVersion;
        }
    }
}

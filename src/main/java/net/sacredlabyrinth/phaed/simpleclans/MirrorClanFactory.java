package net.sacredlabyrinth.phaed.simpleclans;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanMemberSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateSnapshot;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

/**
 * Creates and maintains read-only {@link Clan} mirrors for the {@code events} runtime.
 *
 * <p>A mirror is a lightweight, in-memory projection of a remote clan identified by a
 * {@link LeagueClanRef}. It never touches {@code StorageManager}, economy or the plugin
 * instance, and every public domain mutator on it throws {@link UnsupportedOperationException}.
 * This factory lives in the root package so it can use {@code Clan}'s package-private hooks to
 * update tag/name snapshots and manage ephemeral membership without going through the public
 * (guarded) setters.
 */
public final class MirrorClanFactory {

    private MirrorClanFactory() {
    }

    /**
     * Creates a new read-only mirror from the given composite reference.
     */
    public static Clan create(@NotNull LeagueClanRef ref) {
        return new Clan(ref);
    }

    /**
     * Refreshes the tag/name snapshots of an existing mirror without changing its composite
     * identity, hash or equality. {@code ref} must share the mirror's {@code groupId} and
     * {@code clanId}.
     */
    public static void refresh(@NotNull Clan mirror, @NotNull LeagueClanRef ref) {
        mirror.applyMirrorSnapshot(ref);
    }

    /**
     * Associates an online player to the mirror (ephemeral local membership).
     */
    public static void attachMember(@NotNull Clan mirror, @NotNull ClanPlayer cp) {
        mirror.addMirrorMember(cp);
    }

    /**
     * Removes a previously associated online player from the mirror.
     */
    public static void detachMember(@NotNull Clan mirror, @NotNull UUID playerUuid) {
        mirror.removeMirrorMember(playerUuid);
    }

    public static void replaceFromSnapshot(
            @NotNull Clan mirror,
            @NotNull LeagueClanRef ref,
            @NotNull ClanStateSnapshot snapshot,
            @NotNull java.util.function.Function<UUID, ClanPlayer> playerFactory) {
        mirror.applyMirrorStateFromSnapshot(snapshot, ref);
        mirror.clearMirrorMembersForReplace();
        for (ClanMemberSnapshot memberSnapshot : snapshot.getRoster()) {
            ClanPlayer player = playerFactory.apply(memberSnapshot.getPlayerUuid());
            player.hydrateMembershipFromMember(memberSnapshot, mirror);
            attachMember(mirror, player);
        }
    }
}

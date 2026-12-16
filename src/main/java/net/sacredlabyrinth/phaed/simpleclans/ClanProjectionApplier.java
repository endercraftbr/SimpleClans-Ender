package net.sacredlabyrinth.phaed.simpleclans;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanMemberSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.PlayerStateSnapshot;
import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregate;
import net.sacredlabyrinth.phaed.simpleclans.state.StateAggregateType;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Applies authoritative snapshots to live {@link Clan} / {@link ClanPlayer} instances.
 * Lives in the root package so it can call package-private hydration helpers.
 */
public final class ClanProjectionApplier {

    private ClanProjectionApplier() {
    }

    public static void replaceClanFromSnapshot(@NotNull ClanManager manager, @NotNull ClanStateSnapshot snapshot) {
        StateAggregate aggregate = StateAggregate.clan(snapshot.getClanId());
        if (snapshot.getStateVersion() <= manager.versionOf(aggregate)) {
            return;
        }

        Clan clan = manager.getClanByDatabaseId(snapshot.getClanId());
        String previousTagKey = clan == null ? null : Helper.tagKey(clan.getTag());
        if (clan == null) {
            clan = new Clan();
            clan.hydrateFromSnapshot(snapshot);
            manager.importClan(clan);
        } else {
            if (clan.isMirror()) {
                return;
            }
            clan.hydrateFromSnapshot(snapshot);
            String newTagKey = Helper.tagKey(clan.getTag());
            if (previousTagKey != null && !previousTagKey.equals(newTagKey)) {
                manager.reindexClanTag(previousTagKey, newTagKey, clan);
            }
        }

        Set<UUID> previousMembers = new HashSet<>();
        for (ClanPlayer member : new ArrayList<>(clan.getMembers())) {
            if (member.getUniqueId() != null) {
                previousMembers.add(member.getUniqueId());
            }
        }

        clan.clearMembersForReplace();
        Set<UUID> retainedMembers = new HashSet<>();
        for (ClanMemberSnapshot memberSnapshot : snapshot.getRoster()) {
            UUID memberUuid = memberSnapshot.getPlayerUuid();
            retainedMembers.add(memberUuid);
            ClanPlayer player = manager.getClanPlayer(memberUuid);
            if (player == null) {
                player = new ClanPlayer();
            }
            if (player.getClan() != null && player.getClan() != clan) {
                player.getClan().removeMember(memberUuid);
            }
            player.hydrateMembershipFromMember(memberSnapshot, clan);
            clan.importMember(player);
            manager.importClanPlayer(player);
        }

        for (UUID removedUuid : previousMembers) {
            if (!retainedMembers.contains(removedUuid)) {
                ClanPlayer removed = manager.getClanPlayer(removedUuid);
                if (removed != null && removed.getClan() == clan) {
                    removed.setClan(null);
                    cleanupRemovedMemberLocally(removed);
                }
            }
        }

        manager.recordVersion(aggregate, snapshot.getStateVersion());
    }

    public static void applyPlayerSnapshot(@NotNull ClanManager manager, @NotNull PlayerStateSnapshot snapshot) {
        StateAggregate aggregate = StateAggregate.player(snapshot.getUuid());
        if (snapshot.getStateVersion() <= manager.versionOf(aggregate)) {
            return;
        }

        ClanPlayer player = manager.getClanPlayer(snapshot.getUuid());
        if (player == null) {
            player = new ClanPlayer();
        }
        player.hydrateFromSnapshot(snapshot);
        manager.importClanPlayer(player);
        manager.recordVersion(aggregate, snapshot.getStateVersion());
    }

    public static void deleteAggregate(@NotNull ClanManager manager, @NotNull StateAggregate aggregate, long version) {
        if (version <= manager.versionOf(aggregate)) {
            return;
        }

        if (aggregate.getType() == StateAggregateType.CLAN) {
            Clan clan = manager.getClanByDatabaseId(aggregate.getClanId());
            if (clan != null && !clan.isMirror()) {
                for (ClanPlayer member : new ArrayList<>(clan.getMembers())) {
                    if (member.getUniqueId() != null) {
                        member.setClan(null);
                    }
                }
                manager.removeClan(clan.getTag());
            }
        } else {
            manager.deleteClanPlayerFromMemory(aggregate.getPlayerUuid());
        }
        manager.recordVersion(aggregate, version);
    }

    private static void cleanupRemovedMemberLocally(@NotNull ClanPlayer removed) {
        SimpleClans plugin = SimpleClans.getInstance();
        if (plugin == null || removed.getUniqueId() == null) {
            return;
        }
        if (plugin.getPermissionsManager() != null) {
            plugin.getPermissionsManager().removeClanPermissions(removed);
            plugin.getPermissionsManager().removeClanPlayerPermissions(removed);
        }
        if (plugin.getServer() != null) {
            Player online = plugin.getServer().getPlayer(removed.getUniqueId());
            if (online != null) {
                plugin.getClanManager().updateDisplayName(online);
            }
        }
    }
}

package net.sacredlabyrinth.phaed.simpleclans.proxy.listeners;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Applies a clan-player sync using the clan the live record had before its fields were overwritten.
 * The updated object cannot be used as "previous": it is the same instance.
 */
public final class MembershipReconcile {

    private MembershipReconcile() {
    }

    public static void apply(@Nullable Clan previousClan, @NotNull ClanPlayer current) {
        Clan currentClan = current.getClan();
        if (previousClan != null && !previousClan.equals(currentClan)) {
            previousClan.removeMember(current.getUniqueId());
        }
        if (currentClan != null) {
            currentClan.importMember(current);
        }
    }
}

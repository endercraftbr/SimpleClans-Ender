package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.frames.ClanDetailsFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.frames.ClanProfileFrame;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class ClanFrameFactory {

    public enum ClanViewTarget {
        DETAILS,
        PROFILE
    }

    private ClanFrameFactory() {
    }

    @NotNull
    public static ClanViewTarget resolveViewTarget(@NotNull Clan clan, @NotNull Player viewer) {
        return clan.isMember(viewer) ? ClanViewTarget.DETAILS : ClanViewTarget.PROFILE;
    }

    @Nullable
    public static SCFrame createClanDetailsFrame(@Nullable SCFrame parent, @NotNull Player viewer, @NotNull Clan clan) {
        if (resolveViewTarget(clan, viewer) == ClanViewTarget.PROFILE) {
            return new ClanProfileFrame(parent, viewer, clan);
        }
        return new ClanDetailsFrame(parent, viewer, clan);
    }

    @Nullable
    public static SCFrame createClanProfileFrame(@Nullable SCFrame parent, @NotNull Player viewer, @NotNull Clan clan) {
        if (resolveViewTarget(clan, viewer) == ClanViewTarget.DETAILS) {
            return new ClanDetailsFrame(parent, viewer, clan);
        }
        return new ClanProfileFrame(parent, viewer, clan);
    }

    public static boolean isClanMember(@Nullable Clan clan, @NotNull Player viewer) {
        return clan != null && clan.isMember(viewer);
    }
}

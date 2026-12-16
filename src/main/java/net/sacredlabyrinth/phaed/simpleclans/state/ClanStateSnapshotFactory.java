package net.sacredlabyrinth.phaed.simpleclans.state;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.Helper;
import net.sacredlabyrinth.phaed.simpleclans.utils.YAMLSerializer;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public final class ClanStateSnapshotFactory {

    private ClanStateSnapshotFactory() {
    }

    public static @NotNull ClanStateSnapshot fromClan(@NotNull Clan clan, long stateVersion) {
        List<ClanMemberSnapshot> roster = new ArrayList<>();
        for (ClanPlayer member : clan.getMembers()) {
            roster.add(memberSnapshot(member, clan.getTag()));
        }
        String bannerYaml = clan.getBanner() == null ? null : YAMLSerializer.serialize(clan.getBanner());
        return new ClanStateSnapshot(
                clan.getDatabaseId(),
                clan.isVerified(),
                clan.getTag(),
                clan.getColorTag(),
                clan.getName(),
                clan.getDescription(),
                clan.isFriendlyFire(),
                clan.getFounded(),
                clan.getLastUsed(),
                clan.getPackedAllies(),
                clan.getPackedRivals(),
                clan.getPackedBb(),
                clan.getFlagsWithoutBankSettings(),
                clan.isMemberFeeEnabled(),
                clan.getMemberFee(),
                Helper.ranksToJson(clan.getRanks(), clan.getDefaultRank()),
                bannerYaml,
                stateVersion,
                roster);
    }

    public static @NotNull PlayerStateSnapshot fromClanPlayer(@NotNull ClanPlayer cp, long stateVersion) {
        return new PlayerStateSnapshot(
                cp.getUniqueId(),
                cp.getName(),
                cp.isFriendlyFire(),
                cp.getNeutralKills(),
                cp.getRivalKills(),
                cp.getCivilianKills(),
                cp.getAllyKills(),
                cp.getDeaths(),
                cp.getLastSeen(),
                cp.getPackedPastClans(),
                Helper.resignTimesToJson(cp.getResignTimes()),
                cp.getFlags(),
                Helper.toLanguageTag(cp.getLocale()),
                cp.isMutedAlly(),
                cp.isMuted(),
                stateVersion);
    }

    public static @NotNull PlayerStateSnapshot playerProfilePatch(@NotNull ClanPlayer cp, long expectedVersion) {
        return fromClanPlayer(cp, expectedVersion);
    }

    private static ClanMemberSnapshot memberSnapshot(ClanPlayer member, String clanTag) {
        return new ClanMemberSnapshot(
                member.getUniqueId(),
                member.getName(),
                member.isLeader(),
                member.isTrusted(),
                member.getRankId(),
                member.getJoinDate(),
                clanTag);
    }
}

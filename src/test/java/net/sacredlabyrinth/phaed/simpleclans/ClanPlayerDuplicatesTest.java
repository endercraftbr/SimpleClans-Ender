package net.sacredlabyrinth.phaed.simpleclans;

import net.sacredlabyrinth.phaed.simpleclans.proxy.listeners.MembershipReconcile;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class ClanPlayerDuplicatesTest {

    @Test
    public void onlineRecordIsKeptAndOfflineGhostInAnotherClanIsRetired() {
        Clan nox = clan("nox");
        Clan gld = clan("gld");
        ClanPlayer ghost = player(ClanPlayerDuplicates.offlineUuid("REIZINHOOF"), "REIZINHOOF", nox, 5, 100);
        ClanPlayer real = player(UUID.fromString("26893f73-240e-4a66-99dd-9b7d7305c939"), "REIZINHOOF", gld, 0, 200);

        assertEquals(real.getUniqueId(), ClanPlayerDuplicates.chooseCanonical(Arrays.asList(ghost, real), null).getUniqueId());
        assertEquals(ghost.getUniqueId(), ClanPlayerDuplicates.toRetire(Arrays.asList(ghost, real), null).get(0).getUniqueId());
    }

    @Test
    public void commandPrefersTheRecordInTheIssuerClan() {
        Clan nox = clan("nox");
        Clan gld = clan("gld");
        ClanPlayer ghost = player(ClanPlayerDuplicates.offlineUuid("REIZINHOOF"), "REIZINHOOF", nox, 5, 100);
        ClanPlayer real = player(UUID.fromString("26893f73-240e-4a66-99dd-9b7d7305c939"), "REIZINHOOF", gld, 0, 200);

        assertEquals(ghost.getUniqueId(), ClanPlayerDuplicates.selectForCommand(Arrays.asList(real, ghost), nox).getUniqueId());
    }

    @Test
    public void sameClanOnlineAndOfflineCollapseToOnlineUuid() {
        Clan nox = clan("nox");
        ClanPlayer offline = player(ClanPlayerDuplicates.offlineUuid("FlawleszVictory"), "FlawleszVictory", nox, 0, 100);
        ClanPlayer online = player(UUID.fromString("c1454be3-d01e-404d-8d4a-b65cbd24872c"), "FlawleszVictory", nox, 0, 200);

        assertEquals(online.getUniqueId(), ClanPlayerDuplicates.chooseCanonical(Arrays.asList(offline, online), null).getUniqueId());
        assertEquals(offline.getUniqueId(), ClanPlayerDuplicates.toRetire(Arrays.asList(offline, online), null).get(0).getUniqueId());
    }

    @Test
    public void offlineNameUuidBeatsAnOlderRenamedUuid() {
        Clan nox = clan("nox");
        ClanPlayer currentName = player(ClanPlayerDuplicates.offlineUuid("_SimonF"), "_SimonF", nox, 2, 200);
        ClanPlayer renamed = player(UUID.fromString("6c1b81ab-b98b-3ccb-bd4a-9137129500d1"), "_SimonF", nox, 157, 100);

        assertEquals(currentName.getUniqueId(), ClanPlayerDuplicates.chooseCanonical(Arrays.asList(renamed, currentName), null).getUniqueId());
    }

    @Test
    public void loggedInUuidWinsEvenIfAnotherRecordLooksBetter() {
        Clan nox = clan("nox");
        UUID session = UUID.fromString("26893f73-240e-4a66-99dd-9b7d7305c939");
        ClanPlayer sessionRecord = player(session, "REIZINHOOF", null, 0, 1);
        ClanPlayer ghost = player(ClanPlayerDuplicates.offlineUuid("REIZINHOOF"), "REIZINHOOF", nox, 5, 100);

        assertEquals(sessionRecord.getUniqueId(), ClanPlayerDuplicates.chooseCanonical(Arrays.asList(ghost, sessionRecord), session).getUniqueId());
    }

    @Test
    public void uuidDisplayNameIsAlwaysAGhost() {
        Clan nox = clan("nox");
        ClanPlayer ghost = player(UUID.randomUUID(), "b81be571-9388-3f8c-bc7c-a41232d0284f", nox, 1, 1);

        assertTrue(ClanPlayerDuplicates.isGhostDisplayName(ghost.getName()));
        assertEquals(ghost.getUniqueId(), ClanPlayerDuplicates.ghostNamedRecords(Collections.singletonList(ghost)).get(0).getUniqueId());
    }

    @Test
    public void leavingAClanRemovesTheMemberWhenThePreviousClanIsCapturedBeforeTheUpdate() {
        Clan nox = clan("nox");
        ClanPlayer member = player(UUID.randomUUID(), "LagartoDaNoite", nox, 0, 1);
        nox.importMember(member);
        Clan previousClan = member.getClan();
        member.setClan(null);

        MembershipReconcile.apply(previousClan, member);

        assertEquals(0, nox.getSize());
    }

    private static Clan clan(String tag) {
        Clan clan = new Clan();
        clan.setTag(tag);
        return clan;
    }

    private static ClanPlayer player(UUID uuid, String name, Clan clan, int deaths, long lastSeen) {
        ClanPlayer cp = new ClanPlayer();
        cp.setUniqueId(uuid);
        cp.setName(name);
        cp.setDeaths(deaths);
        cp.setLastSeen(lastSeen);
        cp.setClan(clan);
        return cp;
    }
}

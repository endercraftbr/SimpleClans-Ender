package net.sacredlabyrinth.phaed.simpleclans.state;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.Arrays;
import java.util.UUID;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.REQUIRE_VERIFICATION;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BukkitClanStateProjectionTest {

    private static final long CLAN_ID = 42L;
    private static final String TAG = "TENK";

    private SimpleClans plugin;
    private MockedStatic<SimpleClans> simpleClansStatic;
    private ClanManager manager;
    private BukkitClanStateProjection projection;

    @BeforeEach
    void setUp() {
        plugin = mock(SimpleClans.class);
        SettingsManager settings = mock(SettingsManager.class);
        when(plugin.getSettingsManager()).thenReturn(settings);
        when(settings.is(REQUIRE_VERIFICATION)).thenReturn(false);
        simpleClansStatic = Mockito.mockStatic(SimpleClans.class);
        simpleClansStatic.when(SimpleClans::getInstance).thenReturn(plugin);

        manager = new ClanManager();
        projection = new BukkitClanStateProjection(manager);
    }

    @AfterEach
    void tearDown() {
        simpleClansStatic.close();
    }

    @Test
    void replacingRosterFromThreeMembersToTwoUpdatesIndicesAtomically() {
        UUID alice = UUID.randomUUID();
        UUID bob = UUID.randomUUID();
        UUID carol = UUID.randomUUID();

        projection.replace(clanSnapshot(1L, members(
                member(alice, "Alice", 1L),
                member(bob, "Bob", 1L),
                member(carol, "Carol", 1L))));

        Clan clan = manager.getClan(TAG);
        assertNotNull(clan);
        assertEquals(3, clan.getMembers().size());
        assertEquals(1L, projection.versionOf(StateAggregate.clan(CLAN_ID)));

        projection.replace(clanSnapshot(2L, members(
                member(alice, "Alice", 2L),
                member(bob, "Bob", 2L))));

        clan = manager.getClan(TAG);
        assertEquals(2, clan.getMembers().size());
        assertTrue(clan.isMember(alice));
        assertTrue(clan.isMember(bob));
        assertFalse(clan.isMember(carol));
        assertEquals(2L, projection.versionOf(StateAggregate.clan(CLAN_ID)));

        ClanPlayer removedCarol = manager.getAnyClanPlayer(carol);
        assertNotNull(removedCarol);
        assertNull(removedCarol.getClan());
    }

    @Test
    void staleSnapshotIsIgnoredWithoutChangingRoster() {
        UUID alice = UUID.randomUUID();
        projection.replace(clanSnapshot(3L, members(member(alice, "Alice", 3L))));
        Clan clan = manager.getClan(TAG);
        assertEquals(1, clan.getMembers().size());

        projection.replace(clanSnapshot(2L));

        assertEquals(1, clan.getMembers().size());
        assertEquals(3L, projection.versionOf(StateAggregate.clan(CLAN_ID)));
    }

    @Test
    void duplicateSnapshotVersionIsIgnored() {
        UUID alice = UUID.randomUUID();
        projection.replace(clanSnapshot(4L, members(member(alice, "Alice", 4L))));
        Clan clan = manager.getClan(TAG);
        clan.setName("Before");

        projection.replace(clanSnapshot(4L, members(member(alice, "AliceRenamed", 4L))));

        assertEquals("Before", clan.getName());
        assertEquals("Alice", manager.getClanPlayer(alice).getName());
    }

    @Test
    void memberTransferMovesPlayerBetweenClans() {
        UUID player = UUID.randomUUID();
        projection.replace(clanSnapshot(1L, TAG, CLAN_ID, Arrays.asList(member(player, "Mover", 1L))));
        projection.replace(clanSnapshot(1L, "OTHER", 99L, Arrays.asList(member(player, "Mover", 1L, "OTHER"))));

        Clan oldClan = manager.getClan(TAG);
        Clan newClan = manager.getClan("OTHER");
        assertNotNull(oldClan);
        assertNotNull(newClan);
        assertFalse(oldClan.isMember(player));
        assertTrue(newClan.isMember(player));
        assertEquals(newClan, manager.getClanPlayer(player).getClan());
    }

    @Test
    void offlinePlayerSnapshotUpdatesProfileWithoutOnlineHandle() {
        UUID offline = UUID.randomUUID();
        PlayerStateSnapshot snapshot = new PlayerStateSnapshot(
                offline, "Offline", false, 2, 1, 0, 0, 3, 10L,
                "OLD", "{}", "{}", "en", false, false, 1L);

        projection.replace(snapshot);

        ClanPlayer player = manager.getAnyClanPlayer(offline);
        assertNotNull(player);
        assertEquals("Offline", player.getName());
        assertEquals(2, player.getNeutralKills());
        assertEquals(1L, projection.versionOf(StateAggregate.player(offline)));
    }

    @Test
    void deleteRemovesClanAndClearsMembership() {
        UUID alice = UUID.randomUUID();
        projection.replace(clanSnapshot(5L, members(member(alice, "Alice", 5L))));

        projection.delete(StateAggregate.clan(CLAN_ID), 6L);

        assertNull(manager.getClan(TAG));
        assertNull(manager.getClanPlayer(alice));
        assertNotNull(manager.getAnyClanPlayer(alice));
        assertNull(manager.getAnyClanPlayer(alice).getClan());
        assertEquals(6L, projection.versionOf(StateAggregate.clan(CLAN_ID)));
    }

    @Test
    void tagReindexKeepsLookupByNameAndUuid() {
        UUID alice = UUID.randomUUID();
        projection.replace(clanSnapshot(1L, members(member(alice, "Alice", 1L))));

        projection.replace(clanSnapshot(2L, "NEW", CLAN_ID, Arrays.asList(member(alice, "Alice", 2L))));

        assertNull(manager.getClan(TAG));
        Clan clan = manager.getClan("NEW");
        assertNotNull(clan);
        assertEquals(CLAN_ID, clan.getDatabaseId());
        assertEquals(clan, manager.getClanByPlayerUniqueId(alice));
        assertEquals("Alice", manager.getAnyClanPlayer(alice).getName());
    }

    private static ClanMemberSnapshot member(UUID uuid, String name, long joinDate) {
        return new ClanMemberSnapshot(uuid, name, false, false, "", joinDate, TAG);
    }

    private static ClanMemberSnapshot member(UUID uuid, String name, long joinDate, String tag) {
        return new ClanMemberSnapshot(uuid, name, false, false, "", joinDate, tag);
    }

    private static ClanMemberSnapshot[] members(ClanMemberSnapshot... members) {
        return members;
    }

    private static ClanStateSnapshot clanSnapshot(long version, ClanMemberSnapshot... roster) {
        return clanSnapshot(version, TAG, CLAN_ID, Arrays.asList(roster));
    }

    private static ClanStateSnapshot clanSnapshot(long version, String tag, long clanId, java.util.List<ClanMemberSnapshot> roster) {
        return new ClanStateSnapshot(
                clanId,
                false,
                tag,
                tag,
                tag,
                "",
                false,
                1L,
                1L,
                "",
                "",
                "",
                "",
                false,
                0.0,
                "",
                null,
                version,
                roster);
    }
}

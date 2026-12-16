package net.sacredlabyrinth.phaed.simpleclans.state;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StateContractsTest {

    private static final UUID PLAYER_UUID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID EVENT_ID = UUID.fromString("00000000-0000-0000-0000-000000000099");

    @Test
    void defensiveCopyOfRoster() {
        ClanMemberSnapshot member = sampleMember();
        List<ClanMemberSnapshot> mutableRoster = new ArrayList<>();
        mutableRoster.add(member);

        ClanStateSnapshot snapshot = sampleClanSnapshot(mutableRoster);

        assertThrows(UnsupportedOperationException.class,
                () -> snapshot.getRoster().add(sampleMember()));

        mutableRoster.clear();
        assertEquals(1, snapshot.getRoster().size());
        assertEquals(member, snapshot.getRoster().get(0));
    }

    @Test
    void emptyGroupIdRejected() {
        StateAggregate aggregate = new StateAggregate(StateAggregateType.CLAN, "1");

        assertThrows(IllegalArgumentException.class,
                () -> new StateEvent(EVENT_ID, "", aggregate, 1L, StateEventType.SNAPSHOT, "{}", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> new StateEvent(EVENT_ID, "   ", aggregate, 1L, StateEventType.SNAPSHOT, "{}", 1L));
    }

    @Test
    void invalidVersionRejected() {
        StateAggregate aggregate = new StateAggregate(StateAggregateType.CLAN, "1");

        assertThrows(IllegalArgumentException.class,
                () -> new StateEvent(EVENT_ID, "survival", aggregate, 0L, StateEventType.SNAPSHOT, "{}", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> new StateEvent(EVENT_ID, "survival", aggregate, -1L, StateEventType.RELEASE, "{}", 1L));
    }

    @Test
    void unknownSchemaVersionInJson() {
        StateEvent event = sampleStateEvent();
        String json = StateEvent.toJson(event).replace("\"schemaVersion\":1", "\"schemaVersion\":99");

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> StateEvent.fromJson(json));
        assertEquals("unsupported schema version: 99", ex.getMessage());
    }

    @Test
    void clanStateSnapshotRoundTrip() {
        ClanStateSnapshot original = sampleClanSnapshot(Collections.singletonList(sampleMember()));

        ClanStateSnapshot decoded = ClanStateSnapshot.fromJson(ClanStateSnapshot.toJson(original));

        assertEquals(original, decoded);
        assertNotSame(original.getRoster(), decoded.getRoster());
    }

    @Test
    void playerStateSnapshotRoundTrip() {
        PlayerStateSnapshot original = samplePlayerSnapshot();

        PlayerStateSnapshot decoded = PlayerStateSnapshot.fromJson(PlayerStateSnapshot.toJson(original));

        assertEquals(original, decoded);
    }

    @Test
    void stateEventRoundTrip() {
        StateEvent original = sampleStateEvent();

        StateEvent decoded = StateEvent.fromJson(StateEvent.toJson(original));

        assertEquals(original, decoded);
    }

    private static ClanMemberSnapshot sampleMember() {
        return new ClanMemberSnapshot(
                PLAYER_UUID,
                "Tanz",
                true,
                false,
                "officer",
                1_700_000_000_000L,
                "abc"
        );
    }

    private static ClanStateSnapshot sampleClanSnapshot(List<ClanMemberSnapshot> roster) {
        return new ClanStateSnapshot(
                1L,
                true,
                "abc",
                "&babc",
                "Alpha Clan",
                "description",
                false,
                1_600_000_000_000L,
                1_700_000_000_000L,
                "ally1,ally2",
                "rival1",
                "bb-line-1|bb-line-2",
                "{\"warring\":false}",
                true,
                12.5D,
                "{\"ranks\":[]}",
                "banner: yaml",
                7L,
                roster
        );
    }

    private static PlayerStateSnapshot samplePlayerSnapshot() {
        return new PlayerStateSnapshot(
                PLAYER_UUID,
                "Tanz",
                false,
                10,
                5,
                2,
                3,
                4,
                1_700_000_000_000L,
                "old1,old2",
                "{\"old1\":123}",
                "{\"rank\":\"officer\"}",
                "pt_BR",
                true,
                false,
                9L
        );
    }

    private static StateEvent sampleStateEvent() {
        return new StateEvent(
                EVENT_ID,
                "survival",
                new StateAggregate(StateAggregateType.CLAN, "1"),
                7L,
                StateEventType.SNAPSHOT,
                ClanStateSnapshot.toJson(sampleClanSnapshot(Collections.singletonList(sampleMember()))),
                1_700_000_000_123L
        );
    }
}

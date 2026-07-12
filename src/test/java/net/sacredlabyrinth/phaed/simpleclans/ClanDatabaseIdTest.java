package net.sacredlabyrinth.phaed.simpleclans;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClanDatabaseIdTest {

    @Test
    void databaseIdDefaultsToZero() {
        assertEquals(0L, new Clan().getDatabaseId());
    }

    @Test
    void databaseIdRoundTripsThroughSetter() {
        Clan clan = new Clan();
        clan.setDatabaseId(42L);
        assertEquals(42L, clan.getDatabaseId());
    }
}

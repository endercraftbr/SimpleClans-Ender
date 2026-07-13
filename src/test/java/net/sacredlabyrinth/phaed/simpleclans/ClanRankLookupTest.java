package net.sacredlabyrinth.phaed.simpleclans;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class ClanRankLookupTest {

    @Test
    void getRankFindsLegacyRankWithColorPrefixByNormalizedQuery() {
        Clan clan = new Clan();
        clan.createRank("&1frozen_soul");

        Rank rank = clan.getRank("frozen_soul");

        assertNotNull(rank);
        assertEquals("&1frozen_soul", rank.getName());
    }
}

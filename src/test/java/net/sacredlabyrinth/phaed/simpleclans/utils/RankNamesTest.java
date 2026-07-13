package net.sacredlabyrinth.phaed.simpleclans.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RankNamesTest {

    @Test
    void normalizeIdStripsColorsAndFormatsSlug() {
        assertEquals("frozen_soul", RankNames.normalizeId("&1Frozen Soul"));
        assertEquals("moderador", RankNames.normalizeId("Moderador"));
    }

    @Test
    void isValidIdAcceptsSimpleSlugs() {
        assertTrue(RankNames.isValidId("frozen_soul"));
        assertTrue(RankNames.isValidId("mod2"));
        assertFalse(RankNames.isValidId("a"));
        assertFalse(RankNames.isValidId(""));
    }

    @Test
    void matchesFindsLegacyRankWithColorPrefix() {
        assertTrue(RankNames.matches("&1frozen_soul", "frozen_soul"));
        assertTrue(RankNames.matches("frozen_soul", "&1frozen_soul"));
        assertFalse(RankNames.matches("other_rank", "frozen_soul"));
    }
}

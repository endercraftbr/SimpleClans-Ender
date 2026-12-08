package net.sacredlabyrinth.phaed.simpleclans;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ClanPlayerRankPlaceholderTest {

    private ClanPlayer playerWithRank(String displayName) {
        Clan clan = new Clan();
        clan.setRanks(new ArrayList<>(Collections.singletonList(new Rank("mod", displayName, Collections.emptySet()))));
        ClanPlayer player = new ClanPlayer();
        player.setName("Member");
        player.setClan(clan);
        player.setRank("mod");
        return player;
    }

    @Test
    void placeholderStripsMalformedMiniMessageTags() {
        ClanPlayer player = playerWithRank("<gradient:#000000#FFFFFF>Moderador</gradient>");

        assertEquals("Moderador", player.getFormattedRankDisplayName());
    }

    @Test
    void placeholderConvertsValidFormattingToLegacyCodes() {
        ClanPlayer player = playerWithRank("<red>Moderador");

        String formatted = player.getFormattedRankDisplayName();
        assertFalse(formatted.contains("<"), () -> "Raw tag leaked: " + formatted);
        assertEquals("§cModerador", formatted);
    }

    @Test
    void placeholderIsEmptyWithoutRank() {
        assertEquals("", new ClanPlayer().getFormattedRankDisplayName());
    }
}

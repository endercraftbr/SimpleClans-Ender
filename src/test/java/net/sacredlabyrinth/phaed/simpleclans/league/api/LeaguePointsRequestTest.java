package net.sacredlabyrinth.phaed.simpleclans.league.api;

import net.sacredlabyrinth.phaed.simpleclans.league.LeagueScope;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class LeaguePointsRequestTest {

    @Test
    public void rejectsZeroDelta() {
        LeagueClanRef clan = new LeagueClanRef("survival", 1L, "abc", "Alpha");

        assertThrows(IllegalArgumentException.class,
                () -> new LeaguePointsRequest(clan, 0, LeagueScope.MENSAL, "reason", "admin", "key-1"));
    }

    @Test
    public void rejectsBlankMetadata() {
        LeagueClanRef clan = new LeagueClanRef("survival", 1L, "abc", "Alpha");

        assertThrows(IllegalArgumentException.class,
                () -> new LeaguePointsRequest(clan, 5, LeagueScope.MENSAL, " ", "admin", "key-1"));
        assertThrows(IllegalArgumentException.class,
                () -> new LeaguePointsRequest(clan, 5, LeagueScope.MENSAL, "reason", " ", "key-1"));
        assertThrows(IllegalArgumentException.class,
                () -> new LeaguePointsRequest(clan, 5, LeagueScope.MENSAL, "reason", "admin", " "));
    }

    @Test
    public void resultEntriesAreImmutable() {
        List<net.sacredlabyrinth.phaed.simpleclans.league.LeaguePointEntry> entries = new ArrayList<>();
        LeaguePointsResult result = LeaguePointsResult.applied(entries);

        assertThrows(UnsupportedOperationException.class,
                () -> result.getEntries().add(null));
    }

    @Test
    public void trimsReasonAndMetadata() {
        LeagueClanRef clan = new LeagueClanRef("survival", 1L, "abc", "Alpha");
        LeaguePointsRequest request = new LeaguePointsRequest(clan, 5, LeagueScope.MENSAL,
                "  event win  ", "  titansbattle  ", "  op-key  ");

        assertEquals("event win", request.getReason());
        assertEquals("titansbattle", request.getCreatedBy());
        assertEquals("op-key", request.getOperationKey());
        assertTrue(request.getPointsDelta() > 0);
    }
}

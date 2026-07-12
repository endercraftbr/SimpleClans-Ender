package net.endercraft.clanleague.redis;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

public class LeagueRedisBusTest {

    @Test
    public void pointsEventRoundTrip() {
        LeagueInvalidateEvent original = new LeagueInvalidateEvent(
                LeagueInvalidateEvent.Kind.POINTS, "monthly-2026-07", "survival", 42L);
        String encoded = LeagueInvalidateEvent.encode(original);
        LeagueInvalidateEvent decoded = LeagueInvalidateEvent.decode(encoded);

        assertEquals(LeagueInvalidateEvent.Kind.POINTS, decoded.getKind());
        assertEquals("monthly-2026-07", decoded.getPeriodSlug());
        assertEquals("survival", decoded.getGroupId());
        assertEquals(Long.valueOf(42L), decoded.getClanId());
    }

    @Test
    public void periodEventRoundTrip() {
        LeagueInvalidateEvent original = new LeagueInvalidateEvent(
                LeagueInvalidateEvent.Kind.PERIOD, "season-2026", null, null);
        LeagueInvalidateEvent decoded = LeagueInvalidateEvent.decode(LeagueInvalidateEvent.encode(original));

        assertEquals(LeagueInvalidateEvent.Kind.PERIOD, decoded.getKind());
        assertEquals("season-2026", decoded.getPeriodSlug());
        assertNull(decoded.getGroupId());
        assertNull(decoded.getClanId());
    }
}

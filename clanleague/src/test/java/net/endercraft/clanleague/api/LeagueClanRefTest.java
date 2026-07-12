package net.endercraft.clanleague.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class LeagueClanRefTest {

    @Test
    public void equalsIgnoresSnapshots() {
        LeagueClanRef first = new LeagueClanRef("survival", 42L, "abc", "Alpha");
        LeagueClanRef second = new LeagueClanRef("survival", 42L, "xyz", "Renamed");

        assertEquals(first, second);
        assertEquals(first.hashCode(), second.hashCode());
    }

    @Test
    public void sameTagDifferentGroupsAreDistinct() {
        LeagueClanRef survival = new LeagueClanRef("survival", 10L, "abc", "Alpha");
        LeagueClanRef oneblock = new LeagueClanRef("oneblock", 10L, "abc", "Alpha");

        assertNotEquals(survival, oneblock);
    }

    @Test
    public void rejectsNonPositiveClanId() {
        assertThrows(IllegalArgumentException.class,
                () -> new LeagueClanRef("survival", 0L, "abc", "Alpha"));
    }
}

package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

public class LeagueMenuIdentityTest {

    @Test
    public void copyPreservesLeagueClanIdentity() {
        MenuContext context = new MenuContext(mock(Player.class));
        context.setLeagueClanGroupId("survival");
        context.setLeagueClanId(42L);
        context.setLeagueClanTag("alpha");
        context.putPlaceholder("clan_group_name", "Survival");

        MenuContext copy = context.copy();

        assertEquals("survival", copy.getLeagueClanGroupId());
        assertEquals(42L, copy.getLeagueClanId());
        assertEquals("alpha", copy.getLeagueClanTag());
        assertEquals("Survival", copy.placeholders().get("clan_group_name"));
    }
}

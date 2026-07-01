package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class MenuPlaceholderResolverTest {

    @Test
    void resolvesCustomContextPlaceholdersWithoutManagers() {
        MenuPlaceholderResolver resolver = new MenuPlaceholderResolver(null, null);
        Player player = mock(Player.class);
        MenuContext context = new MenuContext(player);
        context.putPlaceholder("position", "3");
        context.putPlaceholder("kdr", "1.5");

        assertEquals("Rank #3", resolver.resolve("Rank #{position}", player, context));
        assertTrue(resolver.resolveLore(java.util.Collections.singletonList("KDR: {kdr}"), player, context)
                .contains("KDR: 1.5"));
    }
}

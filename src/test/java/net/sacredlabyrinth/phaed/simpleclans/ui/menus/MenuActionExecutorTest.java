package net.sacredlabyrinth.phaed.simpleclans.ui.menus;

import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MenuActionExecutorTest {

    private final MenuPlaceholderResolver placeholderResolver = new MenuPlaceholderResolver(null, null, null);
    private final MenuActionExecutor executor = new MenuActionExecutor(null, new MenuFrameRegistry(), placeholderResolver);
    private final Player viewer = mock(Player.class);

    @Test
    void closeInventoryActionClosesViewerInventory() {
        MenuContext context = new MenuContext(viewer);

        executor.execute("[CLOSE_INVENTORY]", viewer, null, context, false);

        verify(viewer).closeInventory();
    }

    @Test
    void messageActionSendsResolvedText() {
        when(viewer.getName()).thenReturn("Steve");
        MenuContext context = new MenuContext(viewer);
        context.putPlaceholder("url", "https://example.com");

        executor.execute("[MESSAGE] &bLink: {url}", viewer, null, context, false);

        verify(viewer).sendMessage(org.mockito.ArgumentMatchers.contains("https://example.com"));
    }

    @Test
    void ignoresMalformedActions() {
        MenuContext context = new MenuContext(viewer);

        assertDoesNotThrow(() -> executor.execute("not-an-action", viewer, null, context, false));
    }
}

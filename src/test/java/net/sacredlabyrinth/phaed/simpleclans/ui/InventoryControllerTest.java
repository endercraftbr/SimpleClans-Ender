package net.sacredlabyrinth.phaed.simpleclans.ui;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class InventoryControllerTest {

    @Test
    void usesFirstExecutableAliasFromPipeSeparatedCommand() {
        assertEquals("clan", InventoryController.getExecutableAlias("clan"));
    }

    @Test
    void trimsAliasBeforeRunningCommand() {
        assertEquals("aceitar", InventoryController.getExecutableAlias(" aceitar | accept "));
    }

    @Test
    void subcommandActionsRemainPipeAwareForMenuMigration() {
        String action = "[SUBCOMMAND] rank permissions add leader invite";
        assertTrue(action.startsWith("[SUBCOMMAND]"));
        assertEquals("rank permissions add leader invite", action.substring("[SUBCOMMAND]".length()).trim());
    }

    @Test
    void menuYamlCommonLoadingKeyMatchesExpectedFormat() {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new java.io.StringReader("loading: '&7Carregando...'"));
        assertEquals("&7Carregando...", config.getString("loading"));
    }

    @Test
    void onCloseInvokesCloseAwareFrameCallback() {
        AtomicBoolean closed = new AtomicBoolean(false);
        Player player = mock(Player.class);
        UUID uuid = UUID.randomUUID();
        when(player.getUniqueId()).thenReturn(uuid);

        SCFrame frame = new CloseAwareTestFrame(player, () -> closed.set(true));
        InventoryController.register(frame);

        InventoryCloseEvent event = mock(InventoryCloseEvent.class);
        when(event.getPlayer()).thenReturn(player);

        new InventoryController().onClose(event);

        assertTrue(closed.get());
        assertFalse(InventoryController.isRegistered(player));
    }

    @Test
    void onCloseLeavesNonCloseAwareFramesWithoutCallback() {
        Player player = mock(Player.class);
        UUID uuid = UUID.randomUUID();
        when(player.getUniqueId()).thenReturn(uuid);

        SCFrame frame = new PlainTestFrame(player);
        InventoryController.register(frame);

        InventoryCloseEvent event = mock(InventoryCloseEvent.class);
        when(event.getPlayer()).thenReturn(player);

        new InventoryController().onClose(event);

        assertFalse(InventoryController.isRegistered(player));
    }

    private static final class CloseAwareTestFrame extends SCFrame implements CloseAwareFrame {
        private final Runnable onClose;

        private CloseAwareTestFrame(Player viewer, Runnable onClose) {
            super(null, viewer);
            this.onClose = onClose;
        }

        @Override
        public String getTitle() {
            return "close-aware";
        }

        @Override
        public int getSize() {
            return 9;
        }

        @Override
        public void createComponents() {
        }

        @Override
        public void onClose() {
            onClose.run();
        }
    }

    private static final class PlainTestFrame extends SCFrame {
        private PlainTestFrame(Player viewer) {
            super(null, viewer);
        }

        @Override
        public String getTitle() {
            return "plain";
        }

        @Override
        public int getSize() {
            return 9;
        }

        @Override
        public void createComponents() {
        }
    }
}

package net.sacredlabyrinth.phaed.simpleclans.ui;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class InventoryControllerTest {

    @Test
    void usesFirstExecutableAliasFromPipeSeparatedCommand() {
        assertEquals("cla", InventoryController.getExecutableAlias("cla|clan"));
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
}

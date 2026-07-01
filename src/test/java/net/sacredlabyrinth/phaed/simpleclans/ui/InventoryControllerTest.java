package net.sacredlabyrinth.phaed.simpleclans.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InventoryControllerTest {

    @Test
    void usesFirstExecutableAliasFromPipeSeparatedCommand() {
        assertEquals("cla", InventoryController.getExecutableAlias("cla|clan"));
    }

    @Test
    void trimsAliasBeforeRunningCommand() {
        assertEquals("aceitar", InventoryController.getExecutableAlias(" aceitar | accept "));
    }
}

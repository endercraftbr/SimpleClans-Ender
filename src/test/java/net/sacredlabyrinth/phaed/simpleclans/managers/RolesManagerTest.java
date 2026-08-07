package net.sacredlabyrinth.phaed.simpleclans.managers;

import net.sacredlabyrinth.phaed.simpleclans.RankPermission;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RolesManagerTest {

    @TempDir
    Path tempDir;

    @Test
    void loadsDisplayNameDescriptionCategoryAndMaterial() throws IOException {
        Path rolesFile = tempDir.resolve("roles.yml");
        writeRolesFile(rolesFile,
                "categories:\n" +
                "  bank:\n" +
                "    display-name: \"&6Banco\"\n" +
                "    order: 10\n" +
                "permissions:\n" +
                "  bank.withdraw:\n" +
                "    display-name: \"&6Sacar\"\n" +
                "    description:\n" +
                "      - \"&7Retira dinheiro\"\n" +
                "    category: bank\n" +
                "    material: GOLD_INGOT\n");

        RolesManager manager = new RolesManager(null, rolesFile.toFile(), Logger.getLogger("RolesManagerTest"));
        manager.load();

        assertEquals("Sacar", strip(manager.getDisplayName("bank.withdraw")));
        assertEquals(Arrays.asList("Retira dinheiro"), manager.getDescriptionLines("bank.withdraw").stream()
                .map(RolesManagerTest::strip)
                .collect(Collectors.toList()));
        assertEquals("bank", manager.getCategoryId("bank.withdraw"));
        assertEquals("Banco", strip(manager.getCategoryDisplayName("bank.withdraw")));
        assertEquals(10, manager.getCategoryOrder("bank"));
        assertEquals("GOLD_INGOT", manager.getMaterialName("bank.withdraw"));
    }

    @Test
    void fallsBackToTechnicalIdAndEnumCategoryWhenMissing() throws IOException {
        Path rolesFile = tempDir.resolve("roles.yml");
        writeRolesFile(rolesFile, "permissions: {}\n");

        RolesManager manager = new RolesManager(null, rolesFile.toFile(), Logger.getLogger("RolesManagerTest"));
        manager.load();

        assertEquals("unknown.permission", manager.getDisplayName("unknown.permission"));
        assertTrue(manager.getDescriptionLines("unknown.permission").isEmpty());
        assertEquals("info", manager.getCategoryId("unknown.permission"));
        assertEquals("moderation", manager.getCategoryId("invite"));
        assertEquals("PAPER", manager.getMaterialName("unknown.permission"));
    }

    @Test
    void permissionComparatorOrdersByCategoryThenDisplayName() throws IOException {
        Path rolesFile = tempDir.resolve("roles.yml");
        writeRolesFile(rolesFile,
                "categories:\n" +
                "  bank:\n" +
                "    display-name: \"&6Banco\"\n" +
                "    order: 10\n" +
                "  moderation:\n" +
                "    display-name: \"&cModeração\"\n" +
                "    order: 40\n" +
                "permissions:\n" +
                "  bank.balance:\n" +
                "    display-name: \"&6Ver saldo\"\n" +
                "    category: bank\n" +
                "  invite:\n" +
                "    display-name: \"&aConvidar\"\n" +
                "    category: moderation\n" +
                "  kick:\n" +
                "    display-name: \"&cExpulsar\"\n" +
                "    category: moderation\n");

        RolesManager manager = new RolesManager(null, rolesFile.toFile(), Logger.getLogger("RolesManagerTest"));
        manager.load();

        List<String> ordered = Arrays.stream(RankPermission.values())
                .filter(permission -> Arrays.asList("bank.balance", "invite", "kick").contains(permission.toString()))
                .sorted(manager.permissionComparator())
                .map(RankPermission::toString)
                .collect(Collectors.toList());

        assertEquals(Arrays.asList("bank.balance", "invite", "kick"), ordered);
    }

    @Test
    void formatPermissionLineIncludesSummaryAndTechnicalId() throws IOException {
        Path rolesFile = tempDir.resolve("roles.yml");
        writeRolesFile(rolesFile,
                "permissions:\n" +
                "  invite:\n" +
                "    display-name: \"&aConvidar\"\n" +
                "    description:\n" +
                "      - \"&7Convida jogadores\"\n");

        RolesManager manager = new RolesManager(null, rolesFile.toFile(), Logger.getLogger("RolesManagerTest"));
        manager.load();

        String line = strip(manager.formatPermissionLine("invite"));
        assertTrue(line.contains("Convidar"));
        assertTrue(line.contains("Convida jogadores"));
        assertTrue(line.contains("(invite)"));
    }

    @Test
    void loadsBundledDefaultsWhenRolesFileMissing() {
        File rolesFile = tempDir.resolve("roles.yml").toFile();
        assertFalse(rolesFile.exists());

        RolesManager manager = new RolesManager(null, rolesFile, Logger.getLogger("RolesManagerTest"));
        manager.load();

        assertTrue(rolesFile.exists(), "Bundled roles.yml should be copied when missing");
        assertFalse(manager.getDisplayName("bank.withdraw").equals("bank.withdraw"));
        assertFalse(manager.getDescriptionLines("bank.withdraw").isEmpty());
    }

    private static void writeRolesFile(Path rolesFile, String content) throws IOException {
        Files.write(rolesFile, content.getBytes(StandardCharsets.UTF_8));
    }

    private static String strip(String value) {
        return value.replaceAll("§.", "");
    }
}

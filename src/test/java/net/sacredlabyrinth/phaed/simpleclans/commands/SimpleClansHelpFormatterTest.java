package net.sacredlabyrinth.phaed.simpleclans.commands;

import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SimpleClansHelpFormatterTest {

    @Test
    void formatsCompactCommandLineWithoutParameters() {
        assertEquals(ChatUtils.parseColors("&7- &#d919ff/clan ajuda &8- &7Mostra os comandos de clã"),
                SimpleClansHelpFormatter.formatCommandLine("/clan ajuda", "", "Mostra os comandos de clã"));
    }

    @Test
    void formatsCompactCommandLineWithParameters() {
        assertEquals(ChatUtils.parseColors("&7- &#d919ff/clan criar &f<tag> <nome> &8- &7Cria um clã"),
                SimpleClansHelpFormatter.formatCommandLine("/clan criar", "<tag> <nome>", "Cria um clã"));
    }

    @Test
    void formatsShortPageFooter() {
        assertEquals(ChatUtils.parseColors("&8Página &f2&8/&f4"),
                SimpleClansHelpFormatter.formatPageFooter(2, 4));
    }

    @Test
    void resolvesAcfTranslationDescription() {
        assertEquals("Abre a GUI", SimpleClansHelpFormatter.resolveDescription(
                "{@@command.description.clan}", key -> "Abre a GUI"));
    }

    @Test
    void keepsManualDescriptionsUnchanged() {
        assertEquals("Descrição manual", SimpleClansHelpFormatter.resolveDescription(
                "Descrição manual", key -> "unused"));
    }

    @Test
    void keepsBlankAndMalformedDescriptionsUnchanged() {
        assertEquals("", SimpleClansHelpFormatter.resolveDescription("", key -> "unused"));
        assertEquals("{@command.description.clan}", SimpleClansHelpFormatter.resolveDescription(
                "{@command.description.clan}", key -> "unused"));
    }
}

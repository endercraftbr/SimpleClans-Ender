package net.sacredlabyrinth.phaed.simpleclans.commands;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SimpleClansHelpFormatterTest {

    @Test
    void formatsCompactCommandLineWithoutParameters() {
        assertEquals("\u00a77- \u00a7b/clan ajuda \u00a78- \u00a77Mostra os comandos de cl\u00e3",
                SimpleClansHelpFormatter.formatCommandLine("/clan ajuda", "", "Mostra os comandos de cl\u00e3"));
    }

    @Test
    void formatsCompactCommandLineWithParameters() {
        assertEquals("\u00a77- \u00a7b/clan criar \u00a7f<tag> <nome> \u00a78- \u00a77Cria um cl\u00e3",
                SimpleClansHelpFormatter.formatCommandLine("/clan criar", "<tag> <nome>", "Cria um cl\u00e3"));
    }

    @Test
    void formatsShortPageFooter() {
        assertEquals("\u00a78P\u00e1gina 2/4", SimpleClansHelpFormatter.formatPageFooter(2, 4));
    }

    @Test
    void resolvesAcfTranslationDescription() {
        assertEquals("Abre a GUI", SimpleClansHelpFormatter.resolveDescription(
                "{@@command.description.clan}", key -> "Abre a GUI"));
    }

    @Test
    void keepsManualDescriptionsUnchanged() {
        assertEquals("Descri\u00e7\u00e3o manual", SimpleClansHelpFormatter.resolveDescription(
                "Descri\u00e7\u00e3o manual", key -> "unused"));
    }

    @Test
    void keepsBlankAndMalformedDescriptionsUnchanged() {
        assertEquals("", SimpleClansHelpFormatter.resolveDescription("", key -> "unused"));
        assertEquals("{@command.description.clan}", SimpleClansHelpFormatter.resolveDescription(
                "{@command.description.clan}", key -> "unused"));
    }
}

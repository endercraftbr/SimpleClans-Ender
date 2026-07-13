package net.sacredlabyrinth.phaed.simpleclans.commands;

import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SimpleClansHelpFormatterTest {

    @Test
    void formatsCompactCommandLineWithoutParameters() {
        assertEquals("&7- &#d919ff/clan ajuda &8- &7Mostra os comandos de clã",
                SimpleClansHelpFormatter.formatCommandLine("/clan ajuda", "", "Mostra os comandos de clã"));
    }

    @Test
    void formatsCompactCommandLineWithParameters() {
        assertEquals("&7- &#d919ff/clan criar &f<tag> <nome> &8- &7Cria um clã",
                SimpleClansHelpFormatter.formatCommandLine("/clan criar", "<tag> <nome>", "Cria um clã"));
    }

    @Test
    void formatsShortPageFooter() {
        assertEquals("&8Página &f2&8/&f4", SimpleClansHelpFormatter.formatPageFooter(2, 4));
    }

    @Test
    void parsedCommandLineWithParametersSurvivesDoubleParse() {
        String line = SimpleClansHelpFormatter.formatCommandLine("/clan confiar", "<membro>", "Confia em um membro");
        String parsed = ChatUtils.parseColors(line);
        assertEquals(parsed, ChatUtils.parseColors(parsed));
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

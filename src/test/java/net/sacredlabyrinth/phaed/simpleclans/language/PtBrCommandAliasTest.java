package net.sacredlabyrinth.phaed.simpleclans.language;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PtBrCommandAliasTest {

    @Test
    void leagueAdminAliasesUsePortuguesePrimaryNames() throws IOException {
        Properties aliases = loadPtBrMessages();

        assertEquals("temporada", aliases.getProperty("season.command"));
        assertEquals("adicionarpontos", aliases.getProperty("addpoints.command"));
        assertEquals("removerpontos", aliases.getProperty("removepoints.command"));
        assertEquals("registros", aliases.getProperty("entries.command"));
        assertEquals("premios", aliases.getProperty("rewards.command"));
        assertEquals("executar", aliases.getProperty("run.command"));
    }

    @Test
    void friendlyFireAliasesUsePortuguesePrimaryNames() throws IOException {
        Properties aliases = loadPtBrMessages();

        assertEquals("fogoamigo", aliases.getProperty("ff.command"));
        assertEquals("ffclan", aliases.getProperty("clanff.command"));
        assertEquals("ffglobal", aliases.getProperty("globalff.command"));
    }

    @Test
    void inviteRequestMessageContainsNotificationAndActions() throws IOException {
        Properties messages = loadPtBrMessages();

        String requestMessage = messages.getProperty("request.message");
        assertTrue(requestMessage.contains("{1}"));
        assertTrue(requestMessage.contains("%accept%"));
        assertTrue(requestMessage.contains("%deny%"));
        assertTrue(requestMessage.contains("/clan aceitar"));
    }

    private Properties loadPtBrMessages() throws IOException {
        Properties properties = new Properties();
        try (InputStream input = getClass().getClassLoader().getResourceAsStream("messages_pt_BR.properties")) {
            if (input == null) {
                throw new IOException("messages_pt_BR.properties not found");
            }
            properties.load(new InputStreamReader(input, StandardCharsets.UTF_8));
        }
        return properties;
    }
}

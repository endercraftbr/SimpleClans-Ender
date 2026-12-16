package net.sacredlabyrinth.phaed.simpleclans.commands.general;

import co.aikar.commands.annotation.CommandAlias;
import co.aikar.commands.annotation.Subcommand;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GeneralCommandsAcceptAliasTest {

    @Test
    void acceptSupportsRootAndClanSubcommandAliases() throws Exception {
        Method accept = GeneralCommands.class.getMethod("accept", Player.class, ClanPlayer.class);

        assertEquals("%accept", accept.getAnnotation(CommandAlias.class).value());
        assertEquals("%accept", accept.getAnnotation(Subcommand.class).value());
    }
}

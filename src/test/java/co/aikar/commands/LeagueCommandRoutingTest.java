package co.aikar.commands;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.commands.ClanInput;
import net.sacredlabyrinth.phaed.simpleclans.commands.clan.LeagueCommands;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.bukkit.command.SimpleCommandMap;
import org.bukkit.plugin.PluginDescriptionFile;
import org.bukkit.plugin.PluginManager;
import org.bukkit.scheduler.BukkitScheduler;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * "tournament" and "player" must be routed as subcommands, not read as the clan tag of "addpoints".
 * Lives in ACF's package to reach its package-private command router.
 */
class LeagueCommandRoutingTest {

    /**
     * ACF looks up CraftServer's command map reflectively
     */
    public interface ServerWithCommandMap extends Server {
        SimpleCommandMap getCommandMap();
    }

    @Test
    void addPointsSubcommandsAreNotReadAsAClanTag() {
        SimpleClans plugin = mock(SimpleClans.class);
        ServerWithCommandMap server = mock(ServerWithCommandMap.class);
        when(server.getCommandMap()).thenReturn(mock(SimpleCommandMap.class));
        when(plugin.getServer()).thenReturn(server);
        when(plugin.getName()).thenReturn("SimpleClans");
        when(plugin.getLogger()).thenReturn(Logger.getLogger("LeagueCommandRoutingTest"));
        when(plugin.getDescription()).thenReturn(new PluginDescriptionFile("SimpleClans", "test", "main"));
        when(server.getPluginManager()).thenReturn(mock(PluginManager.class));
        when(server.getScheduler()).thenReturn(mock(BukkitScheduler.class));

        try (MockedStatic<Bukkit> bukkit = Mockito.mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getServer).thenReturn(server);
            bukkit.when(Bukkit::getHelpMap).thenReturn(mock(org.bukkit.help.HelpMap.class));
            bukkit.when(Bukkit::getPluginManager).thenReturn(mock(PluginManager.class));
            bukkit.when(Bukkit::getVersion).thenReturn("git-Paper (MC: 1.16.4)");
            bukkit.when(Bukkit::getBukkitVersion).thenReturn("1.16.4-R0.1-SNAPSHOT");

            BukkitCommandManager manager = new BukkitCommandManager(plugin);
            manager.getCommandReplacements().addReplacement("clan", "clan");
            manager.registerDependency(ClanManager.class, mock(ClanManager.class));
            manager.getCommandContexts().registerContext(ClanInput.class, context -> null);
            manager.registerCommand(new LeagueCommands());

            assertEquals("addTournamentPoints",
                    route(manager, "league addpoints tournament Steve 5 BOTH weekly prize"));
            assertEquals("addTournamentPoints",
                    route(manager, "league addpoints Tournament Steve 5 BOTH prize"));
            assertEquals("addPointsByPlayer", route(manager, "league addpoints player Steve 5 BOTH prize"));
            assertEquals("addPoints", route(manager, "league addpoints nox 5 BOTH prize"));
        }
    }

    private static String route(BukkitCommandManager manager, String input) {
        CommandRouter router = new CommandRouter(manager);
        RootCommand root = manager.getRootCommand("clan");
        CommandRouter.RouteSearch search = router.routeCommand(root, "clan", input.split(" "), false);
        return router.matchCommand(search, false).cmd.method.getName();
    }
}

package net.sacredlabyrinth.phaed.simpleclans.listeners;

import net.sacredlabyrinth.phaed.simpleclans.activeclan.ActiveClanMirrorRegistry;
import net.sacredlabyrinth.phaed.simpleclans.activeclan.DefaultActiveClanService;
import net.sacredlabyrinth.phaed.simpleclans.activeclan.api.ActiveClanService;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * Starts active-clan resolution on join and tears down ephemeral mirrors on quit.
 */
public final class ActiveClanPlayerListener implements Listener {

    private final ActiveClanService activeClanService;
    private final ActiveClanMirrorRegistry mirrorRegistry;

    public ActiveClanPlayerListener(@NotNull ActiveClanService activeClanService,
                                    @NotNull ActiveClanMirrorRegistry mirrorRegistry) {
        this.activeClanService = Objects.requireNonNull(activeClanService, "activeClanService");
        this.mirrorRegistry = Objects.requireNonNull(mirrorRegistry, "mirrorRegistry");
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(@NotNull PlayerJoinEvent event) {
        Player player = event.getPlayer();
        activeClanService.ensureActiveClan(player);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(@NotNull PlayerQuitEvent event) {
        Player player = event.getPlayer();
        if (activeClanService instanceof DefaultActiveClanService) {
            ((DefaultActiveClanService) activeClanService).releaseObservation(player.getUniqueId());
        }
        activeClanService.cancelPending(player.getUniqueId());
        mirrorRegistry.detach(player.getUniqueId());
    }
}

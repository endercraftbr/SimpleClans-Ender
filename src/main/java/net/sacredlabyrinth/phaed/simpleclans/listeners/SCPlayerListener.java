package net.sacredlabyrinth.phaed.simpleclans.listeners;

import net.sacredlabyrinth.phaed.simpleclans.*;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer.Channel;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanStateMutationBridge;
import net.sacredlabyrinth.phaed.simpleclans.managers.PermissionsManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.proxy.SyncMethod;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.player.*;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;

import static net.sacredlabyrinth.phaed.simpleclans.ClanPlayer.Channel.CLAN;
import static net.sacredlabyrinth.phaed.simpleclans.ClanPlayer.Channel.NONE;
import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static net.sacredlabyrinth.phaed.simpleclans.chat.SCMessage.Source.SPIGOT;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.*;

/**
 * @author phaed
 */
public class SCPlayerListener extends SCListener {

    private final SettingsManager settingsManager;

    public SCPlayerListener(@NotNull SimpleClans plugin) {
        super(plugin);
        settingsManager = plugin.getSettingsManager();
        registerChatListener();
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onPlayerCommandPreprocess(PlayerCommandPreprocessEvent event) {
        String[] split = event.getMessage().substring(1).split(" ");
        String command = split[0];

        if (settingsManager.is(CLANCHAT_TAG_BASED)) {
            Clan clan = plugin.getClanManager().getClan(command);
            if (clan == null || !clan.isMember(event.getPlayer())) {
                return;
            }
            String replaced = event.getMessage().replaceFirst(command, settingsManager.getString(COMMANDS_CLAN_CHAT));
            event.setMessage(replaced);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void handleChatTags(AsyncPlayerChatEvent event) {
        Player player = event.getPlayer();
        if (isBlacklistedWorld(player)) {
            return;
        }

        ClanPlayer cp = plugin.getClanManager().getAnyClanPlayer(player.getUniqueId());
        String tagLabel = cp != null && cp.isTagEnabled() ? cp.getTagLabel() : null;
        if (settingsManager.is(CHAT_COMPATIBILITY_MODE) && settingsManager.is(DISPLAY_CHAT_TAGS)) {
            if (tagLabel != null) {
                if (player.getDisplayName().contains("{clan}")) {
                    player.setDisplayName(player.getDisplayName().replace("{clan}", tagLabel));
                } else if (event.getFormat().contains("{clan}")) {
                    event.setFormat(event.getFormat().replace("{clan}", tagLabel));
                } else {
                    String format = event.getFormat();
                    event.setFormat(tagLabel + format);
                }
            } else {
                event.setFormat(event.getFormat().replace("{clan}", ""));
                event.setFormat(event.getFormat().replace("tagLabel", ""));
            }
        } else {
            plugin.getClanManager().updateDisplayName(player);
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        final Player player = event.getPlayer();
        if (isBlacklistedWorld(player)) {
            return;
        }
        long joinStart = System.nanoTime();

        boolean skipBbForGroupTransfer = false;
        if (settingsManager.is(BB_SHOW_ON_GROUP_ENTRY_ONLY)
                && plugin.getSyncSettingsManager().getMethod() != SyncMethod.NONE) {
            long step = System.nanoTime();
            skipBbForGroupTransfer = plugin.getProxyManager().isPresentInInstanceGroup(player);
            logJoinStep(player, "isPresentInInstanceGroup", step);
        }

        long step = System.nanoTime();
        plugin.getProxyManager().refreshPresence(player);
        logJoinStep(player, "refreshPresence", step);

        step = System.nanoTime();
        plugin.getRequestManager().refreshNetworkRequests(player);
        logJoinStep(player, "refreshNetworkRequests", step);

        step = System.nanoTime();
        ClanPlayer cp = plugin.getClanManager().getCreateClanPlayer(player.getUniqueId());
        logJoinStep(player, "getCreateClanPlayer", step);

        step = System.nanoTime();
        updatePlayerName(player);
        logJoinStep(player, "updatePlayerName", step);

        step = System.nanoTime();
        plugin.getClanManager().updateDisplayName(player);
        logJoinStep(player, "updateDisplayName", step);

        step = System.nanoTime();
        plugin.getPermissionsManager().addPlayerPermissions(cp);
        logJoinStep(player, "addPlayerPermissions", step);

        final boolean skipBb = skipBbForGroupTransfer;
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            if (!player.isOnline()) {
                return;
            }
            long deferredStep = System.nanoTime();
            plugin.getPermissionsManager().addClanPermissions(cp);
            logJoinStep(player, "addClanPermissions(deferred)", deferredStep);

            if (settingsManager.is(BB_SHOW_ON_LOGIN) && cp.isBbEnabled() && cp.getClan() != null
                    && !skipBb) {
                deferredStep = System.nanoTime();
                cp.getClan().displayBb(player, settingsManager.getInt(BB_LOGIN_SIZE));
                logJoinStep(player, "displayBb(deferred)", deferredStep);
            }
        }, 1L);

        logJoinStep(player, "onPlayerJoin(total)", joinStart);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (!settingsManager.is(TELEPORT_HOME_ON_SPAWN) || isBlacklistedWorld(player)) {
            return;
        }

        Clan clan = plugin.getClanManager().getClanByPlayerUniqueId(player.getUniqueId());
        Location home;
        if (clan != null && (home = clan.getHomeLocation()) != null) {
            String homeServer = new Flags(clan.getFlags()).getString("homeServer", "");
            if (homeServer.isEmpty() || plugin.getProxyManager().getServerName().equals(homeServer)) {
                event.setRespawnLocation(plugin.getTeleportManager().getSafe(home));
            }
        }
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        ClanPlayer cp = plugin.getClanManager().getClanPlayer(event.getPlayer());
        if (cp != null) {
            Clan clan = Objects.requireNonNull(cp.getClan());
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (clan.getOnlineMembers().isEmpty()) {
                    plugin.getProtectionManager().setWarExpirationTime(cp.getClan(),
                            settingsManager.getMinutes(WAR_DISCONNECT_EXPIRATION_TIME));
                }
            });
        }
        if (isBlacklistedWorld(event.getPlayer())) {
            return;
        }

        plugin.getProxyManager().removePresence(event.getPlayer());
        plugin.getPermissionsManager().removeClanPlayerPermissions(cp);
        persistLastSeenAsync(event.getPlayer());
        plugin.getRequestManager().endPendingRequest(event.getPlayer().getName());
    }

    @EventHandler
    public void onPlayerKick(PlayerKickEvent event) {
        if (isBlacklistedWorld(event.getPlayer())) {
            return;
        }

        persistLastSeenAsync(event.getPlayer());
    }

    private void persistLastSeenAsync(@NotNull Player player) {
        ClanPlayer cp = plugin.getClanManager().getAnyClanPlayer(player.getUniqueId());
        if (cp == null) {
            return;
        }
        cp.updateLastSeen();
        UUID playerUuid = player.getUniqueId();
        Clan clan = cp.getClan();
        if (clan != null) {
            clan.updateLastUsed();
        }
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            ClanPlayer asyncCp = plugin.getClanManager().getAnyClanPlayer(playerUuid);
            if (asyncCp == null) {
                return;
            }
            ClanStateMutationBridge.applyUpdatePlayer(plugin, asyncCp).whenComplete((result, error) -> {
                if (error != null) {
                    plugin.getLogger().log(Level.WARNING,
                            "Failed to persist last seen for " + playerUuid, error);
                }
            });
            Clan asyncClan = asyncCp.getClan();
            if (asyncClan != null) {
                ClanStateMutationBridge.applyUpdateClan(plugin, asyncClan).whenComplete((result, error) -> {
                    if (error != null) {
                        plugin.getLogger().log(Level.WARNING,
                                "Failed to persist clan last used for " + playerUuid, error);
                    }
                });
            }
        });
    }

    private void logJoinStep(@NotNull Player player, @NotNull String step, long startedAtNanos) {
        if (!plugin.getLogger().isLoggable(Level.FINE)) {
            return;
        }
        long elapsedMs = (System.nanoTime() - startedAtNanos) / 1_000_000L;
        plugin.getLogger().fine("join-step " + step + " for " + player.getName() + " took " + elapsedMs + "ms");
    }

    private void registerChatListener() {
        EventPriority priority = EventPriority.valueOf(settingsManager.getString(CLANCHAT_LISTENER_PRIORITY));
        plugin.getServer().getPluginManager().registerEvent(AsyncPlayerChatEvent.class, this, priority, (l, e) -> {
            if (!(e instanceof AsyncPlayerChatEvent)) {
                return;
            }
            AsyncPlayerChatEvent event = (AsyncPlayerChatEvent) e;
            Player chatPlayer = event.getPlayer();
            ClanPlayer cp = plugin.getClanManager().getClanPlayer(chatPlayer.getUniqueId());
            if (cp == null || isBlacklistedWorld(chatPlayer)) {
                return;
            }

            PermissionsManager pm = plugin.getPermissionsManager();
            String clanChatMessage = getClanChatShortcutMessage(event.getMessage());
            if (clanChatMessage != null) {
                if (!pm.has(chatPlayer, "simpleclans.member.chat")) {
                    ChatBlock.sendMessage(chatPlayer, lang("insufficient.permissions", chatPlayer));
                    event.setCancelled(true);
                    return;
                }
                plugin.getChatManager().processChat(SPIGOT, CLAN, cp, clanChatMessage);
                event.setCancelled(true);
                return;
            }

            Channel channel = cp.getChannel();
            if (channel != NONE) {
                if ((channel == Channel.ALLY && !pm.has(chatPlayer, "simpleclans.member.ally")) ||
                        (channel == CLAN && !pm.has(chatPlayer, "simpleclans.member.chat"))) {
                    ChatBlock.sendMessage(chatPlayer, lang("insufficient.permissions", chatPlayer));
                    return;
                }
                plugin.getChatManager().processChat(SPIGOT, channel, cp, event.getMessage());
                event.setCancelled(true);
            }
        }, plugin, true);
    }

    @Nullable
    static String getClanChatShortcutMessage(@NotNull String message) {
        return EventsChatListener.getClanChatShortcutMessage(message);
    }

    private void updatePlayerName(@NotNull final Player player) {
        final ClanPlayer cp = plugin.getClanManager().getAnyClanPlayer(player.getUniqueId());

        ClanPlayer duplicate = plugin.getClanManager().findClanPlayerWithDuplicateName(
                player.getName(), player.getUniqueId());

        if (duplicate != null) {
            plugin.getLogger().warning(String.format("Found duplicate for %s, UUIDs: %s, %s", player.getName(),
                    player.getUniqueId(), duplicate.getUniqueId()));
            String previousName = duplicate.getName();
            duplicate.setName(duplicate.getUniqueId().toString());
            plugin.getClanManager().reindexClanPlayerName(duplicate, previousName);
            plugin.getStorageManager().updatePlayerName(duplicate);
        }
        if (cp != null) {
            String previousName = cp.getName();
            cp.setName(player.getName());
            plugin.getClanManager().reindexClanPlayerName(cp, previousName);
            plugin.getStorageManager().updatePlayerName(cp);
        }
    }

}

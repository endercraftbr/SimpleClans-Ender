package net.sacredlabyrinth.phaed.simpleclans.commands.clan;

import co.aikar.commands.BaseCommand;
import co.aikar.commands.annotation.*;
import net.sacredlabyrinth.phaed.simpleclans.*;
import net.sacredlabyrinth.phaed.simpleclans.commands.ClanPlayerInput;
import net.sacredlabyrinth.phaed.simpleclans.conversation.DisbandPrompt;
import net.sacredlabyrinth.phaed.simpleclans.conversation.SCConversation;
import net.sacredlabyrinth.phaed.simpleclans.managers.*;
import net.sacredlabyrinth.phaed.simpleclans.proxy.NetworkActionStatus;
import net.sacredlabyrinth.phaed.simpleclans.proxy.NetworkPlayerRef;
import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import net.sacredlabyrinth.phaed.simpleclans.utils.DiscordSyncLogger;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.Bukkit;

import java.util.Objects;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.*;
import static org.bukkit.ChatColor.AQUA;
import static org.bukkit.ChatColor.RED;

@CommandAlias("%clan")
@Conditions("%basic_conditions|leader")
public class LeaderCommands extends BaseCommand {

    @Dependency
    private SimpleClans plugin;
    @Dependency
    private StorageManager storage;
    @Dependency
    private PermissionsManager permissions;
    @Dependency
    private SettingsManager settings;
    @Dependency
    private RequestManager requestManager;
    @Dependency
    private ClanManager cm;
    @Dependency
    private ChatManager chatManager;

    @Subcommand("%demote")
    @CommandCompletion("@clan_leaders")
    @CommandPermission("simpleclans.leader.demote")
    @Description("{@@command.description.demote}")
    public void demote(Player player,
                       ClanPlayer cp,
                       Clan clan,
                       @Conditions("same_clan") @Name("leader") ClanPlayerInput other) {
        ClanPlayer otherCp = other.getClanPlayer();
        if (!clan.enoughLeadersOnlineToDemote(otherCp)) {
            ChatBlock.sendMessage(player, lang("not.enough.leaders.online.to.vote.on.demotion", player));
            return;
        }
        if (!clan.isLeader(otherCp.getUniqueId())) {
            ChatBlock.sendMessage(player, lang("player.is.not.a.leader.of.your.clan", player));
            return;
        }
        if (clan.getLeaders().size() > 2 && settings.is(CLAN_CONFIRMATION_FOR_DEMOTE)) {
            requestManager.addDemoteRequest(cp, otherCp.getName(), clan);
            ChatBlock.sendMessage(player, lang("demotion.vote.has.been.requested.from.all.leaders",
                    player));
            return;
        }
        clan.addBb(player.getName(), lang("demoted.back.to.member", otherCp.getName()));
        clan.demote(otherCp.getUniqueId());
    }

    @Subcommand("%promote")
    @CommandPermission("simpleclans.leader.promote")
    @CommandCompletion("@network_clan_non_leaders")
    @Description("{@@command.description.promote}")
    public void promote(Player player,
                        Clan clan,
                        ClanPlayer cp,
                        @Conditions("online|same_clan") @Name("member") ClanPlayerInput other) {
        ClanPlayer target = other.getClanPlayer();
        NetworkPlayerRef networkTarget = plugin.getProxyManager().findOnlinePlayer(target.getName()).orElse(null);
        if (networkTarget == null || !networkTarget.getUuid().equals(target.getUniqueId())) {
            ChatBlock.sendMessage(player, lang("other.player.must.be.online", player));
            return;
        }
        plugin.getProxyManager().checkPlayerPermission(networkTarget, "simpleclans.leader.promotable")
                .thenAccept(result -> Bukkit.getScheduler().runTask(plugin,
                        () -> finishPromote(player, clan, cp, target, networkTarget, result)));
    }

    private void finishPromote(Player player, Clan clan, ClanPlayer requester, ClanPlayer target,
                               NetworkPlayerRef networkTarget, NetworkActionStatus result) {
        NetworkPlayerRef current = plugin.getProxyManager().findOnlinePlayer(networkTarget.getName()).orElse(null);
        if (!player.isOnline() || current == null || !current.getUuid().equals(target.getUniqueId())
                || !current.getServerId().equals(networkTarget.getServerId())
                || target.getClan() == null || !clan.equals(target.getClan())) {
            ChatBlock.sendMessage(player, lang("other.player.must.be.online", player));
            return;
        }
        if (result == NetworkActionStatus.UNAVAILABLE) {
            ChatBlock.sendMessage(player, lang("network.sync.unavailable", player));
            return;
        }
        if (result != NetworkActionStatus.ALLOWED) {
            ChatBlock.sendMessage(player, lang("the.player.does.not.have.the.permissions.to.lead.a.clan",
                    player));
            return;
        }
        if (target.getUniqueId().equals(player.getUniqueId())) {
            ChatBlock.sendMessage(player, lang("you.cannot.promote.yourself", player));
            return;
        }
        if (clan.isLeader(target.getUniqueId())) {
            ChatBlock.sendMessage(player, lang("the.player.is.already.a.leader", player));
            return;
        }
        if (settings.is(CLAN_CONFIRMATION_FOR_PROMOTE) && clan.getLeaders().size() > 1) {
            if (plugin.getProxyManager().supportsNetworkRequests()
                    && !"ok".equals(plugin.getProxyManager().getStatus())
                    && clan.getLeaders().stream().anyMatch(leader -> leader.toPlayer() == null)) {
                ChatBlock.sendMessage(player, lang("network.sync.unavailable", player));
                return;
            }
            requestManager.requestAllLeaders(requester, ClanRequest.PROMOTE, target.getName(), "asking.for.the.promotion",
                    player.getName(), target.getName());
            if (!plugin.getProxyManager().supportsNetworkRequests()
                    || !"ok".equals(plugin.getProxyManager().getStatus())) {
                ChatBlock.sendMessage(player, lang("promotion.vote.has.been.requested.from.all.leaders",
                        player));
            }
            return;
        }

        clan.addBb(player.getName(), lang("promoted.to.leader", target.getName()));
        clan.promote(target.getUniqueId());
    }

    @Subcommand("%disband")
    @CommandPermission("simpleclans.leader.disband")
    @Description("{@@command.description.disband}")
    public void disband(Player player, ClanPlayer cp, Clan clan) {
        if (clan.getLeaders().size() != 1) {
            requestManager.requestAllLeaders(cp, ClanRequest.DISBAND, clan.getTag(), "asking.to.disband",
                    player.getName());
            ChatBlock.sendMessage(player, AQUA +
                    lang("clan.disband.vote.has.been.requested.from.all.leaders", player));
            return;
        }

        new SCConversation(plugin, player, new DisbandPrompt()).begin();
    }

    @Subcommand("%verify")
    @CommandPermission("simpleclans.leader.verify")
    @Description("{@@command.description.verify}")
    public void verify(Player player, Clan clan) {
        if (clan.isVerified()) {
            ChatBlock.sendMessageKey(player, "your.clan.already.verified");
            return;
        }
        if (!settings.is(ECONOMY_PURCHASE_CLAN_VERIFY)) {
            ChatBlock.sendMessageKey(player, "staff.member.verify.clan");
            return;
        }
        int minToVerify = settings.getInt(CLAN_MIN_TO_VERIFY);
        if (minToVerify > clan.getMembers().size()) {
            ChatBlock.sendMessage(player, lang("your.clan.must.have.members.to.verify", player, minToVerify));
            return;
        }
        if (cm.purchaseVerification(player)) {
            clan.verifyClan();
            clan.addBb(player.getName(), lang("clan.0.has.been.verified", clan.getName()));
            ChatBlock.sendMessage(player, lang("the.clan.has.been.verified", player));
        }
    }

    @Subcommand("%trust")
    @CommandPermission("simpleclans.leader.settrust")
    @CommandCompletion("@clan_members")
    @Description("{@@command.description.trust}")
    public void trust(Player player, Clan clan, @Conditions("same_clan") @Name("member") ClanPlayerInput trusted) {
        ClanPlayer trustedInput = trusted.getClanPlayer();
        if (player.getUniqueId().equals(trustedInput.getUniqueId())) {
            ChatBlock.sendMessage(player, lang("you.cannot.trust.yourself", player));
            return;
        }
        if (clan.isLeader(trustedInput.getUniqueId())) {
            ChatBlock.sendMessage(player, lang("leaders.are.already.trusted", player));
            return;
        }
        if (trustedInput.isTrusted()) {
            ChatBlock.sendMessage(player, lang("this.player.is.already.trusted", player));
            return;
        }
        clan.addBb(player.getName(), lang("has.been.given.trusted.status.by", trustedInput.getName(),
                player.getName()));
        trustedInput.setTrusted(true);
        ClanStateMutationBridge.runBlocking(plugin,
                ClanStateMutationBridge.applySetTrusted(plugin, clan, trustedInput.getUniqueId(), true));
    }

    @Subcommand("%untrust")
    @CommandPermission("simpleclans.leader.settrust")
    @CommandCompletion("@clan_members")
    @Description("{@@command.description.untrust}")
    public void untrust(Player player, Clan clan, @Conditions("same_clan") @Name("member") ClanPlayerInput trusted) {
        ClanPlayer trustedInput = trusted.getClanPlayer();
        if (trustedInput.getUniqueId().equals(player.getUniqueId())) {
            ChatBlock.sendMessage(player, lang("you.cannot.untrust.yourself", player));
            return;
        }
        if (clan.isLeader(trustedInput.getUniqueId())) {
            ChatBlock.sendMessage(player, lang("leaders.cannot.be.untrusted", player));
            return;
        }
        if (!trustedInput.isTrusted()) {
            ChatBlock.sendMessage(player, lang("this.player.is.already.untrusted", player));
            return;
        }

        clan.addBb(player.getName(), lang("has.been.given.untrusted.status.by", trustedInput.getName(),
                player.getName()));
        trustedInput.setTrusted(false);
        ClanStateMutationBridge.runBlocking(plugin,
                ClanStateMutationBridge.applySetTrusted(plugin, clan, trustedInput.getUniqueId(), false));
    }

    @Subcommand("%rename")
    @CommandPermission("simpleclans.leader.rename")
    @CommandCompletion("@nothing")
    @Description("{@@command.description.rename}")
    public void rename(Player player, ClanPlayer cp, Clan clan, @Name("name") String clanName) {
        if (clanName.contains("&")) {
            ChatBlock.sendMessageKey(cp, "your.clan.name.cannot.contain.color.codes");
            return;
        }
        boolean bypass = plugin.getPermissionsManager().has(player, "simpleclans.mod.bypass");
        if (!bypass) {
            if (ChatUtils.stripColors(clanName).length() > plugin.getSettingsManager().getInt(CLAN_MAX_LENGTH)) {
                ChatBlock.sendMessage(player, lang("your.clan.name.cannot.be.longer.than.characters",
                        player, plugin.getSettingsManager().getInt(CLAN_MAX_LENGTH)));
                return;
            }
            if (ChatUtils.stripColors(clanName).length() <= plugin.getSettingsManager().getInt(CLAN_MIN_LENGTH)) {
                ChatBlock.sendMessage(player, lang("your.clan.name.must.be.longer.than.characters",
                        player, plugin.getSettingsManager().getInt(CLAN_MIN_LENGTH)));
                return;
            }
        }

        if (clan.getLeaders().size() != 1) {
            requestManager.requestAllLeaders(cp, ClanRequest.RENAME, clanName, "asking.to.rename", cp.getName(), clanName);
            ChatBlock.sendMessageKey(cp, "rename.vote.has.been.requested.from.all.leaders");
            return;
        }

        clan.setName(clanName);
        ClanStateMutationBridge.runBlocking(plugin, ClanStateMutationBridge.applyUpdateClan(plugin, clan));

        ChatBlock.sendMessageKey(cp, "you.have.successfully.renamed.your.clan", clanName);
    }

    @Subcommand("%discord %create")
    @CommandPermission("simpleclans.leader.discord.create")
    @Description("{@@command.description.discord.create}")
    @Conditions("verified")
    public void discord(Player player, Clan clan) {
        String status = plugin.getProxyManager().getStatus();
        DiscordSyncLogger.debug(plugin, "manual sync requested by leader clan=" + clan.getTag()
                + " proxy status=" + status);
        plugin.getProxyManager().sendClanThreadSync(clan.getTag());
        if (!"ok".equals(status)) {
            ChatBlock.sendMessageKey(player, "discord.thread.sync.redis.unavailable", status);
        }
        ChatBlock.sendMessageKey(player, "discord.thread.sync.requested");
    }
}

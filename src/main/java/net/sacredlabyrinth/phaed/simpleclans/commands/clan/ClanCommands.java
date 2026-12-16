package net.sacredlabyrinth.phaed.simpleclans.commands.clan;

import co.aikar.commands.BaseCommand;
import co.aikar.commands.annotation.*;
import net.sacredlabyrinth.phaed.simpleclans.*;
import net.sacredlabyrinth.phaed.simpleclans.commands.ClanInput;
import net.sacredlabyrinth.phaed.simpleclans.commands.ClanPlayerInput;
import net.sacredlabyrinth.phaed.simpleclans.conversation.ResignPrompt;
import net.sacredlabyrinth.phaed.simpleclans.conversation.SCConversation;
import net.sacredlabyrinth.phaed.simpleclans.events.TagChangeEvent;
import net.sacredlabyrinth.phaed.simpleclans.managers.*;
import net.sacredlabyrinth.phaed.simpleclans.proxy.NetworkActionStatus;
import net.sacredlabyrinth.phaed.simpleclans.proxy.NetworkClanInvite;
import net.sacredlabyrinth.phaed.simpleclans.proxy.NetworkPlayerRef;
import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import net.sacredlabyrinth.phaed.simpleclans.utils.CurrencyFormat;
import org.bukkit.entity.Player;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.*;
import static org.bukkit.ChatColor.AQUA;
import static org.bukkit.ChatColor.RED;

@CommandAlias("%clan")
@Conditions("%basic_conditions")
public class ClanCommands extends BaseCommand {
    @Dependency
    private SimpleClans plugin;
    @Dependency
    private SettingsManager settings;
    @Dependency
    private ClanManager cm;
    @Dependency
    private StorageManager storage;
    @Dependency
    private PermissionsManager permissions;
    @Dependency
    private RequestManager requestManager;
    @Dependency
    private ProtectionManager protectionManager;

    @Subcommand("%war %start")
    @CommandPermission("simpleclans.leader.war")
    @Conditions("verified|rank:name=WAR_START")
    @Description("{@@command.description.war.start}")
    @CommandCompletion("@rivals")
    public void startWar(Player player, ClanPlayer requester, Clan requestClan, @Conditions("can_war_target") @Name("clan") ClanInput targetClanInput) {
        Clan targetClan = targetClanInput.getClan();

        List<ClanPlayer> onlineLeaders = Helper.stripOffLinePlayers(requestClan.getLeaders());

        if (settings.is(WAR_START_REQUEST_ENABLED)) {
            if (!onlineLeaders.isEmpty()) {
                requestManager.addWarStartRequest(requester, targetClan, requestClan);
                ChatBlock.sendMessage(player, lang("leaders.have.been.asked.to.accept.the.war.request",
                        player, targetClan.getName()));
            } else {
                ChatBlock.sendMessage(player, lang("at.least.one.leader.accept.the.alliance", player));
            }
        } else {
            protectionManager.addWar(requester, requestClan, targetClan);
        }
    }

    @Subcommand("%war %end")
    @CommandPermission("simpleclans.leader.war")
    @Conditions("verified|rank:name=WAR_END")
    @Description("{@@command.description.war.end}")
    @CommandCompletion("@warring_clans")
    public void endWar(ClanPlayer cp, Clan issuerClan, @Name("clan") ClanInput other) {
        Clan war = other.getClan();
        if (issuerClan.isWarring(war.getTag())) {
            requestManager.addWarEndRequest(cp, war, issuerClan);
            ChatBlock.sendMessage(cp, lang("leaders.asked.to.end.rivalry", cp, war.getName()));
        } else {
            ChatBlock.sendMessage(cp, lang("clans.not.at.war", cp));
        }
    }

    @Subcommand("%modtag")
    @CommandPermission("simpleclans.leader.modtag")
    @Conditions("verified|rank:name=MODTAG")
    @Description("{@@command.description.modtag}")
    public void modtag(Player player, Clan clan, @Single @Name("tag") String tag) {
        TagChangeEvent event = new TagChangeEvent(player, clan, tag);
        plugin.getServer().getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }
        tag = event.getNewTag();

        Optional<String> validationError = plugin.getTagValidator().validate(player, tag);
        if (validationError.isPresent()) {
            ChatBlock.sendMessage(player, validationError.get());
            return;
        }

        if (!Helper.tagKey(tag).equals(Helper.tagKey(clan.getTag()))) {
            ChatBlock.sendMessage(player, lang("you.can.only.modify.the.color.and.case.of.the.tag",
                    player));
            return;
        }

        clan.addBb(player.getName(), lang("tag.changed.to.0", ChatUtils.parseColors(tag)));
        clan.changeClanTag(tag);
        cm.updateDisplayName(player);
    }

    @Subcommand("%setbanner")
    @CommandPermission("simpleclans.leader.setbanner")
    @Conditions("verified|rank:name=SETBANNER")
    @Description("{@@command.description.setbanner}")
    public void setbanner(Player player, Clan clan) {
        @SuppressWarnings("deprecation")
        ItemStack hand = player.getItemInHand();
        if (!hand.getType().toString().contains("BANNER")) {
            ChatBlock.sendMessageKey(player, "you.must.hold.a.banner");
            return;
        }

        clan.setBanner(hand);
        ClanStateMutationBridge.runBlocking(plugin, ClanStateMutationBridge.applyUpdateClan(plugin, clan));
        ChatBlock.sendMessageKey(player, "you.changed.clan.banner");
    }

    @Subcommand("%invite")
    @CommandPermission("simpleclans.leader.invite")
    @CommandCompletion("@network_non_members")
    @Conditions("rank:name=INVITE")
    @Description("{@@command.description.invite}")
    public void invite(Player sender, ClanPlayer cp, Clan clan,
                       @Conditions("not_banned|not_in_clan|online:ignore_vanished") @Name("player") ClanPlayerInput invited) {
        ClanPlayer invitedClanPlayer = invited.getClanPlayer();
        if (!invitedClanPlayer.isInviteEnabled()) {
            ChatBlock.sendMessage(sender, lang("invitedplayer.invite.off", sender));
            return;
        }
        NetworkPlayerRef target = plugin.getProxyManager().findOnlinePlayer(invitedClanPlayer.getName()).orElse(null);
        if (target == null || !target.getUuid().equals(invitedClanPlayer.getUniqueId())) {
            ChatBlock.sendMessage(sender, lang("other.player.must.be.online", sender));
            return;
        }
        if (target.getUuid().equals(sender.getUniqueId())) {
            ChatBlock.sendMessage(sender, lang("you.cannot.invite.yourself", sender));
            return;
        }
        plugin.getProxyManager().checkPlayerPermission(target, "simpleclans.member.can-join")
                .thenAccept(result -> Bukkit.getScheduler().runTask(plugin,
                        () -> finishInvite(sender, cp, clan, invitedClanPlayer, target, result)));
    }

    private void finishInvite(Player sender, ClanPlayer requester, Clan clan, ClanPlayer invited,
                              NetworkPlayerRef target, NetworkActionStatus permissionResult) {
        if (!sender.isOnline() || clan.getMembers().stream()
                .noneMatch(member -> member.getUniqueId().equals(sender.getUniqueId()))) {
            return;
        }
        NetworkPlayerRef current = plugin.getProxyManager().findOnlinePlayer(target.getName()).orElse(null);
        if (current == null || !current.getUuid().equals(target.getUuid())
                || !current.getServerId().equals(target.getServerId())) {
            ChatBlock.sendMessage(sender, lang("other.player.must.be.online", sender));
            return;
        }
        if (permissionResult == NetworkActionStatus.UNAVAILABLE) {
            ChatBlock.sendMessage(sender, lang("network.sync.unavailable", sender));
            return;
        }
        if (permissionResult != NetworkActionStatus.ALLOWED) {
            ChatBlock.sendMessage(sender,
                    lang("the.player.doesn.t.not.have.the.permissions.to.join.clans", sender));
            return;
        }
        if (cm.getClanByPlayerUniqueId(target.getUuid()) != null) {
            ChatBlock.sendMessage(sender, lang("the.player.is.already.member.of.another.clan", sender));
            return;
        }
        long minutesBeforeRejoin = cm.getMinutesBeforeRejoin(invited, clan);
        if (minutesBeforeRejoin != 0) {
            ChatBlock.sendMessage(sender,
                    lang("the.player.must.wait.0.before.joining.your.clan.again", sender, minutesBeforeRejoin));
            return;
        }

        int maxMembers = !clan.isVerified()
                ? settings.getInt(CLAN_UNVERIFIED_MAX_MEMBERS) : settings.getInt(CLAN_MAX_MEMBERS);
        if (maxMembers > 0 && clan.getSize() >= maxMembers) {
            ChatBlock.sendMessage(sender, lang("the.clan.members.reached.limit", sender));
            return;
        }
        Player local = Bukkit.getPlayer(target.getUuid());
        if (!plugin.getProxyManager().supportsNetworkRequests()
                || (local != null && !"ok".equals(plugin.getProxyManager().getStatus()))) {
            if (local == null) {
                ChatBlock.sendMessage(sender, lang("network.sync.unavailable", sender));
                return;
            }
            if (requestManager.getPendingInvite(target.getName()).isPresent()) {
                ChatBlock.sendMessage(sender, lang("player.already.has.pending.invite", sender));
                return;
            }
            if (!cm.purchaseInvite(sender)) {
                return;
            }
            requestManager.addInviteRequest(requester, target.getName(), clan);
            ChatBlock.sendMessage(sender, lang("has.been.asked.to.join", sender, target.getName(), clan.getName()));
            return;
        }
        long configuredTtl = (long) Math.max(1, settings.getInt(REQUEST_FREQUENCY))
                * Math.max(1, settings.getInt(REQUEST_MAX));
        int ttlSeconds = (int) Math.min(Integer.MAX_VALUE, configuredTtl);
        NetworkClanInvite networkInvite = new NetworkClanInvite(requester.getUniqueId(), requester.getName(),
                target.getUuid(), target.getName(), clan.getTag(), clan.getName(),
                plugin.getProxyManager().getServerName(), System.currentTimeMillis() + ttlSeconds * 1000L);
        plugin.getProxyManager().createNetworkInvite(networkInvite, ttlSeconds).thenAccept(created ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (!sender.isOnline()) {
                        if (created) {
                            plugin.getProxyManager().cancelNetworkInvite(target.getUuid());
                        }
                        return;
                    }
                    if (!created) {
                        String key = "ok".equals(plugin.getProxyManager().getStatus())
                                ? "player.already.has.pending.invite" : "network.sync.unavailable";
                        ChatBlock.sendMessage(sender, lang(key, sender));
                        return;
                    }
                    if (!cm.purchaseInvite(sender)) {
                        plugin.getProxyManager().cancelNetworkInvite(target.getUuid());
                        return;
                    }
                    plugin.getProxyManager().activateNetworkInvite(networkInvite).thenAccept(activated ->
                            Bukkit.getScheduler().runTask(plugin, () -> {
                                if (!activated) {
                                    cm.refundInvite(sender);
                                    plugin.getProxyManager().cancelNetworkInvite(target.getUuid());
                                    if (sender.isOnline()) {
                                        ChatBlock.sendMessage(sender, lang("network.sync.unavailable", sender));
                                    }
                                    return;
                                }
                                requestManager.notifyNetworkInvite(networkInvite);
                                if (sender.isOnline()) {
                                    ChatBlock.sendMessage(sender, lang("has.been.asked.to.join",
                                            sender, target.getName(), clan.getName()));
                                }
                            }));
                }));
    }

    @Subcommand("%fee %check")
    @Conditions("member_fee_enabled|verified")
    @CommandPermission("simpleclans.member.fee-check")
    @Description("{@@command.description.fee.check}")
    public void checkFee(Player player, Clan clan) {
        ChatBlock.sendMessage(player, AQUA
                + lang("the.fee.is.0.and.its.current.value.is.1", player, clan.isMemberFeeEnabled() ?
                        lang("fee.enabled", player) : lang("fee.disabled", player),
                clan.getMemberFee()
        ));
    }

    @Subcommand("%fee %set")
    @CommandPermission("simpleclans.leader.fee")
    @Conditions("rank:name=FEE_SET|change_fee")
    @Description("{@@command.description.fee.set}")
    public void setFee(Player player, Clan clan, @Name("fee") double fee) {
        fee = Math.abs(fee);
        double maxFee = settings.getDouble(ECONOMY_MAX_MEMBER_FEE);
        if (fee > maxFee) {
            ChatBlock.sendMessage(player, RED
                    + lang("max.fee.allowed.is.0", player, CurrencyFormat.format(maxFee)));
            return;
        }
        if (cm.purchaseMemberFeeSet(player)) {
            clan.setMemberFee(fee);
            clan.addBb(player.getName(), lang("bb.fee.set", CurrencyFormat.format(fee)));
            ChatBlock.sendMessage(player, lang("fee.set", player));
            storage.saveClanBankSettings(clan);
        }
    }

    @Subcommand("%clanff %allow")
    @CommandPermission("simpleclans.leader.ff")
    @Conditions("rank:name=FRIENDLYFIRE")
    @Description("{@@command.description.clanff.allow}")
    public void allowClanFf(Player player, Clan clan) {
        clan.addBb(player.getName(), lang("clan.wide.friendly.fire.is.allowed"));
        clan.setFriendlyFire(true);
        ClanStateMutationBridge.runBlocking(plugin, ClanStateMutationBridge.applyUpdateClan(plugin, clan));
    }

    @Subcommand("%clanff %block")
    @CommandPermission("simpleclans.leader.ff")
    @Description("{@@command.description.clanff.block}")
    public void blockClanFf(Player player, Clan clan) {
        clan.addBb(player.getName(), lang("clan.wide.friendly.fire.blocked"));
        clan.setFriendlyFire(false);
        ClanStateMutationBridge.runBlocking(plugin, ClanStateMutationBridge.applyUpdateClan(plugin, clan));
    }

    @Subcommand("%description")
    @CommandPermission("simpleclans.leader.description")
    @Conditions("verified|rank:name=DESCRIPTION")
    @Description("{@@command.description.description}")
    public void setDescription(Player player, Clan clan, @Name("description") String description) {
        if (description.length() < settings.getInt(CLAN_MIN_DESCRIPTION_LENGTH)) {
            ChatBlock.sendMessage(player, lang("your.clan.description.must.be.longer.than",
                    player, settings.getInt(CLAN_MIN_DESCRIPTION_LENGTH)));
            return;
        }
        if (description.length() > settings.getInt(CLAN_MAX_DESCRIPTION_LENGTH)) {
            ChatBlock.sendMessage(player, lang("your.clan.description.cannot.be.longer.than",
                    player, settings.getInt(CLAN_MAX_DESCRIPTION_LENGTH)));
            return;
        }
        clan.setDescription(description);
        ChatBlock.sendMessage(player, lang("description.changed", player));
        ClanStateMutationBridge.runBlocking(plugin, ClanStateMutationBridge.applyUpdateClan(plugin, clan));
    }

    @Subcommand("%rival %add")
    @CommandPermission("simpleclans.leader.rival")
    @Conditions("verified|rivable|minimum_to_rival|rank:name=RIVAL_ADD")
    @CommandCompletion("@clans:hide_own")
    @Description("{@@command.description.rival.add}")
    public void addRival(Player player, Clan issuerClan, @Conditions("verified|different") @Name("clan") ClanInput rival) {
        Clan rivalInput = rival.getClan();
        if (settings.isUnrivable(rivalInput.getTag())) {
            ChatBlock.sendMessage(player, lang("the.clan.cannot.be.rivaled", player));
            return;
        }
        if (!issuerClan.reachedRivalLimit()) {
            if (!issuerClan.isRival(rivalInput.getTag())) {
                issuerClan.addRival(rivalInput);
                rivalInput.addBb(player.getName(), lang("has.initiated.a.rivalry", issuerClan.getName(),
                        rivalInput.getName()), false);
                issuerClan.addBb(player.getName(), lang("has.initiated.a.rivalry", player.getName(),
                        rivalInput.getName()));
            } else {
                ChatBlock.sendMessage(player, lang("your.clans.are.already.rivals", player));
            }
        } else {
            ChatBlock.sendMessage(player, lang("rival.limit.reached", player));
        }
    }

    @Subcommand("%rival %remove")
    @CommandPermission("simpleclans.leader.rival")
    @Conditions("verified|rank:name=RIVAL_REMOVE")
    @CommandCompletion("@rivals")
    @Description("{@@command.description.rival.remove}")
    public void removeRival(Player player,
                            ClanPlayer cp,
                            Clan issuerClan,
                            @Conditions("different") @Name("clan") ClanInput rival) {
        Clan rivalInput = rival.getClan();
        if (issuerClan.isRival(rivalInput.getTag())) {
            requestManager.addRivalryBreakRequest(cp, rivalInput, issuerClan);
            ChatBlock.sendMessage(player, lang("leaders.asked.to.end.rivalry", player,
                    rivalInput.getName()));
        } else {
            ChatBlock.sendMessage(player, lang("your.clans.are.not.rivals", player));
        }
    }

    @Subcommand("%ally %add")
    @CommandPermission("simpleclans.leader.ally")
    @Conditions("verified|rank:name=ALLY_ADD|minimum_to_ally")
    @CommandCompletion("@clans:hide_own")
    @Description("{@@command.description.ally.add}")
    public void addAlly(Player player,
                        ClanPlayer cp,
                        Clan issuerClan,
                        @Conditions("verified|different") @Name("clan") ClanInput other) {
        Clan input = other.getClan();
        if (issuerClan.isAlly(input.getTag())) {
            ChatBlock.sendMessage(player, lang("your.clans.are.already.allies", player));
            return;
        }
        int maxAlliances = settings.getInt(CLAN_MAX_ALLIANCES);
        if (maxAlliances != -1) {
            if (issuerClan.getAllies().size() >= maxAlliances) {
                ChatBlock.sendMessage(player, lang("your.clan.reached.max.alliances", player));
                return;
            }
            if (input.getAllies().size() >= maxAlliances) {
                ChatBlock.sendMessage(player, lang("other.clan.reached.max.alliances", player));
                return;
            }
        }

        List<ClanPlayer> onlineLeaders = Helper.stripOffLinePlayers(issuerClan.getLeaders());
        if (onlineLeaders.isEmpty()) {
            ChatBlock.sendMessage(player, lang("at.least.one.leader.accept.the.alliance",
                    player));
            return;
        }

        requestManager.addAllyRequest(cp, input, issuerClan);
        ChatBlock.sendMessage(player, lang("leaders.have.been.asked.for.an.alliance",
                player, input.getName()));
    }

    @Subcommand("%ally %remove")
    @Conditions("verified|rank:name=ALLY_REMOVE")
    @CommandPermission("simpleclans.leader.ally")
    @Description("{@@command.description.ally.remove}")
    @CommandCompletion("@allied_clans")
    public void removeAlly(Player player, Clan issuerClan, @Conditions("different|allied_clan") @Name("clan") ClanInput ally) {
        Clan allyInput = ally.getClan();
        issuerClan.removeAlly(allyInput);
        allyInput.addBb(player.getName(), lang("has.broken.the.alliance", issuerClan.getName(),
                allyInput.getName()), false);
        issuerClan.addBb(player.getName(), lang("has.broken.the.alliance", player.getName(),
                allyInput.getName()));
    }

    @Subcommand("%kick")
    @CommandPermission("simpleclans.leader.kick")
    @CommandCompletion("@clan_members:hide_own")
    @Conditions("rank:name=KICK")
    @Description("{@@command.description.kick}")
    public void kick(@Conditions("clan_member") Player sender,
                     @Conditions("same_clan") @Name("member") ClanPlayerInput other) {
        ClanPlayer clanPlayer = other.getClanPlayer();
        if (sender.getUniqueId().equals(clanPlayer.getUniqueId())) {
            ChatBlock.sendMessage(sender, lang("you.cannot.kick.yourself", sender));
            return;
        }

        Clan clan = cm.getClanByPlayerUniqueId(sender.getUniqueId());
        if (Objects.requireNonNull(clan).isLeader(clanPlayer.getUniqueId())) {
            ChatBlock.sendMessage(sender, lang("you.cannot.kick.another.leader", sender));
            return;
        }

        if (!clan.removePlayerFromClan(clanPlayer.getUniqueId())) {
            ChatBlock.sendMessage(sender, lang("state.sync.unavailable", sender));
            return;
        }
        clan.addBb(sender.getName(), lang("has.been.kicked.by", clanPlayer.getName(),
                sender.getName(), sender));
    }

    @Subcommand("%resign %confirm")
    @CommandPermission("simpleclans.member.resign")
    @Description("{@@command.description.resign}")
    @HelpSearchTags("leave")
    public void resignConfirm(Player player, ClanPlayer cp, Clan clan) {
        if (clan.isPermanent() || !clan.isLeader(player) || clan.getLeaders().size() > 1) {
            cp.addResignTime(clan.getTag());
            if (!clan.removePlayerFromClan(player.getUniqueId(), true)) {
                ChatBlock.sendMessage(cp, lang("state.sync.unavailable", player));
                return;
            }
            clan.addBb(player.getName(), lang("0.has.resigned", player.getName()));

            ChatBlock.sendMessage(cp, lang("resign.success", player));
        } else if (clan.isLeader(player) && clan.getLeaders().size() == 1) {
            clan.disband(player, true, false);
            ChatBlock.sendMessage(cp, lang("clan.has.been.disbanded", player, clan.getName()));
        } else {
            ChatBlock.sendMessage(cp,
                    lang("last.leader.cannot.resign.you.must.appoint.another.leader.or.disband.the.clan", player));
        }
    }

    @Subcommand("%resign")
    @CommandPermission("simpleclans.member.resign")
    @Description("{@@command.description.resign}")
    @HelpSearchTags("leave")
    public void resign(@Conditions("clan_member") Player player) {
        new SCConversation(plugin, player, new ResignPrompt()).begin();
    }
}

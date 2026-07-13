package net.sacredlabyrinth.phaed.simpleclans.proxy.listeners;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.proxy.InviteRequestPayload;
import net.sacredlabyrinth.phaed.simpleclans.proxy.RedisManager;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public class InviteRequest extends MessageListener {

    public InviteRequest(RedisManager redis) {
        super(redis);
    }

    @Override
    public void accept(String payload) {
        InviteRequestPayload invite = getGson().fromJson(payload, InviteRequestPayload.class);
        if (invite == null || invite.getTargetName() == null || invite.getClanTag() == null) {
            return;
        }

        Player target = Bukkit.getPlayerExact(invite.getTargetName());
        if (target == null) {
            return;
        }

        Clan clan = getClanManager().getClan(invite.getClanTag());
        if (clan == null) {
            return;
        }

        ClanPlayer requester = getClanManager().getAnyClanPlayer(invite.getRequesterName());
        if (requester == null) {
            return;
        }

        redis.getPlugin().getRequestManager().receiveRemoteInviteRequest(
                requester, invite.getTargetName(), clan, invite.getMessage());
    }
}

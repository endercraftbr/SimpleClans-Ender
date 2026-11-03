package net.sacredlabyrinth.phaed.simpleclans.proxy.listeners;

import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.proxy.RedisManager;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.debug;

public class DeleteClan extends MessageListener {

    public DeleteClan(RedisManager redis) {
        super(redis);
    }

    @Override
    public void accept(String payload) {
        String tag = payload;
        getClanManager().clearClanRelations(tag);
        getClanManager().removeClan(tag);
        for (ClanPlayer cp : getClanManager().getAllClanPlayers()) {
            if (tag.equals(cp.getTag())) {
                cp.setClan(null);
                cp.setJoinDate(0);
                cp.setRank(null);
                cp.setLeader(false);
            }
        }
        debug(String.format("Deleted clan %s", tag));
    }

}

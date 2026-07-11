package net.sacredlabyrinth.phaed.simpleclans.proxy.listeners;

import net.sacredlabyrinth.phaed.simpleclans.proxy.RedisManager;

import java.util.UUID;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.debug;

public class DeleteClanPlayer extends MessageListener {

    public DeleteClanPlayer(RedisManager redis) {
        super(redis);
    }

    @Override
    public void accept(String payload) {
        UUID uuid = UUID.fromString(payload);
        getClanManager().deleteClanPlayerFromMemory(uuid);
        debug(String.format("Deleted cp %s", uuid));
    }

}

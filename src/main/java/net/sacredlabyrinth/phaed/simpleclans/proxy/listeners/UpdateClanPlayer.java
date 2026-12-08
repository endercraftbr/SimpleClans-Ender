package net.sacredlabyrinth.phaed.simpleclans.proxy.listeners;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.proxy.RedisManager;
import org.jetbrains.annotations.Nullable;

public class UpdateClanPlayer extends Update<ClanPlayer> {

    public UpdateClanPlayer(RedisManager redis) {
        super(redis);
    }

    @Override
    protected Class<ClanPlayer> getType() {
        return ClanPlayer.class;
    }

    @Override
    protected @Nullable ClanPlayer getCurrent(ClanPlayer clanPlayer) {
        return getClanManager().getAnyClanPlayer(clanPlayer.getUniqueId());
    }

    @Override
    protected void insert(ClanPlayer clanPlayer) {
        getClanManager().importClanPlayer(clanPlayer);
    }

    @Override
    protected @Nullable Object captureState(ClanPlayer current) {
        return current.getClan();
    }

    @Override
    protected void afterUpdate(ClanPlayer current, @Nullable Object previousState) {
        MembershipReconcile.apply(previousState instanceof Clan ? (Clan) previousState : null, current);
    }

}

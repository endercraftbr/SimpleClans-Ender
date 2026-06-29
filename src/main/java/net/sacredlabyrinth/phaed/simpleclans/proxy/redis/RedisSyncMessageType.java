package net.sacredlabyrinth.phaed.simpleclans.proxy.redis;

public enum RedisSyncMessageType {
    CLAN_CHANGED,
    CLAN_DELETED,
    CLANPLAYER_CHANGED,
    CLANPLAYER_DELETED,
    LEAGUE_PERIOD_CHANGED,
    LEAGUE_POINTS_CHANGED,
    LEAGUE_REWARD_RUN_CHANGED,
    CHAT_MESSAGE,
    BROADCAST_MESSAGE,
    PRIVATE_MESSAGE
}

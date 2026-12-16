package net.sacredlabyrinth.phaed.simpleclans.league;

public enum LeagueRole {
    CORE,
    NODE;

    public static LeagueRole fromConfig(String raw) {
        return "core".equalsIgnoreCase(raw) ? CORE : NODE;
    }
}

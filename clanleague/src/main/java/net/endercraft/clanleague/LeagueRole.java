package net.endercraft.clanleague;

public enum LeagueRole {
    CORE,
    NODE;

    public static LeagueRole fromConfig(String raw) {
        return "core".equalsIgnoreCase(raw) ? CORE : NODE;
    }
}

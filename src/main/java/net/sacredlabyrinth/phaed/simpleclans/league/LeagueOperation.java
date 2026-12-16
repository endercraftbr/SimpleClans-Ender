package net.sacredlabyrinth.phaed.simpleclans.league;

public enum LeagueOperation {
    ADD_MENSAL,
    ADD_TEMPORADA,
    ADD_AMBOS,
    REMOVE_MENSAL,
    REMOVE_TEMPORADA,
    REMOVE_AMBOS;

    public static LeagueOperation forPeriod(LeagueScope scope, LeaguePeriodType periodType, int pointsDelta) {
        boolean add = pointsDelta > 0;
        if (scope == LeagueScope.MENSAL) {
            return add ? ADD_MENSAL : REMOVE_MENSAL;
        }
        if (scope == LeagueScope.TEMPORADA) {
            return add ? ADD_TEMPORADA : REMOVE_TEMPORADA;
        }
        if (periodType == LeaguePeriodType.MONTHLY) {
            return add ? ADD_MENSAL : REMOVE_MENSAL;
        }
        return add ? ADD_TEMPORADA : REMOVE_TEMPORADA;
    }

    public boolean isAdd() {
        return name().startsWith("ADD");
    }
}

package net.endercraft.clanleague.domain;

public enum LeagueOperation {
    ADD_MONTHLY,
    ADD_SEASON,
    ADD_BOTH,
    REMOVE_MONTHLY,
    REMOVE_SEASON,
    REMOVE_BOTH;

    public static LeagueOperation forPeriod(net.endercraft.clanleague.api.LeagueScope scope,
                                            LeaguePeriodType periodType, int pointsDelta) {
        boolean add = pointsDelta > 0;
        if (scope == net.endercraft.clanleague.api.LeagueScope.MONTHLY) {
            return add ? ADD_MONTHLY : REMOVE_MONTHLY;
        }
        if (scope == net.endercraft.clanleague.api.LeagueScope.SEASON) {
            return add ? ADD_SEASON : REMOVE_SEASON;
        }
        if (periodType == LeaguePeriodType.MONTHLY) {
            return add ? ADD_MONTHLY : REMOVE_MONTHLY;
        }
        return add ? ADD_SEASON : REMOVE_SEASON;
    }

    public boolean isAdd() {
        return name().startsWith("ADD");
    }
}

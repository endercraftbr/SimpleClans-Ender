package net.endercraft.clanleague.api;

import java.util.concurrent.CompletionStage;

public interface LeaguePointsService {

    CompletionStage<LeaguePointsResult> submit(LeaguePointsRequest request);
}

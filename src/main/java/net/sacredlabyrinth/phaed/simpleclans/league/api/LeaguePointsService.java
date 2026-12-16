package net.sacredlabyrinth.phaed.simpleclans.league.api;

import java.util.concurrent.CompletionStage;

public interface LeaguePointsService {

    CompletionStage<LeaguePointsResult> submit(LeaguePointsRequest request);
}

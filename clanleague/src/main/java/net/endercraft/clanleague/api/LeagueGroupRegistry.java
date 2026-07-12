package net.endercraft.clanleague.api;

import java.util.Map;
import java.util.Optional;

public interface LeagueGroupRegistry {

    Optional<String> findDisplayName(String groupId);

    Map<String, String> getGroups();
}

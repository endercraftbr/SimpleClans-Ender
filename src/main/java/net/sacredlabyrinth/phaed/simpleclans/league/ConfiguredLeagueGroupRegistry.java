package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueGroupRegistry;
import net.sacredlabyrinth.phaed.simpleclans.managers.LeagueSettingsManager;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public final class ConfiguredLeagueGroupRegistry implements LeagueGroupRegistry {

    private final Map<String, String> groups;

    public ConfiguredLeagueGroupRegistry(LeagueSettingsManager settings) {
        this(settings.getGroups());
    }

    ConfiguredLeagueGroupRegistry(Map<String, String> groups) {
        Map<String, String> validated = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : groups.entrySet()) {
            if (entry.getKey() == null || entry.getKey().trim().isEmpty()) {
                throw new IllegalStateException("league.groups contains an empty group id");
            }
            String displayName = entry.getValue() == null ? "" : entry.getValue().trim();
            if (displayName.isEmpty()) {
                throw new IllegalStateException("league.groups." + entry.getKey() + ".display-name is required");
            }
            validated.put(entry.getKey().trim(), displayName);
        }
        this.groups = Collections.unmodifiableMap(validated);
    }

    @Override
    public Optional<String> findDisplayName(String groupId) {
        if (groupId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(groups.get(groupId.trim()));
    }

    @Override
    public Map<String, String> getGroups() {
        return groups;
    }
}

package net.sacredlabyrinth.phaed.simpleclans.runtime;

import net.sacredlabyrinth.phaed.simpleclans.league.LeagueRole;

import java.util.Locale;

/**
 * The operating mode of a SimpleClans instance, configured via {@code instance.runtime}
 * in {@code sync.yml}.
 *
 * <ul>
 *     <li>{@link #FULL} - complete clan plugin with local storage; must run as {@link LeagueRole#NODE}.</li>
 *     <li>{@link #LEAGUE_ONLY} - global league core with no local clan storage; must run as {@link LeagueRole#CORE}.</li>
 *     <li>{@link #EVENTS} - dedicated events server reading remote clan sources; must run as {@link LeagueRole#CORE}.</li>
 * </ul>
 */
public enum ClanRuntime {
    FULL("full"),
    LEAGUE_ONLY("league-only"),
    EVENTS("events");

    private final String configValue;

    ClanRuntime(String configValue) {
        this.configValue = configValue;
    }

    /**
     * Strictly parses {@code instance.runtime} from configuration.
     *
     * @param raw the raw configuration value
     * @return the matching runtime
     * @throws IllegalArgumentException if {@code raw} is null, blank, or not one of
     *                                   {@code full}, {@code league-only}, or {@code events} (case-insensitive)
     */
    public static ClanRuntime fromConfig(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException("instance.runtime is required; expected one of full, league-only, events");
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT);
        for (ClanRuntime runtime : values()) {
            if (runtime.configValue.equals(normalized)) {
                return runtime;
            }
        }
        throw new IllegalArgumentException("instance.runtime is invalid: '" + raw
                + "'; expected one of full, league-only, events");
    }

    /**
     * @param role the configured {@code league.role}
     * @return whether this runtime is allowed to run with the given league role
     */
    public boolean supports(LeagueRole role) {
        switch (this) {
            case FULL:
                return role == LeagueRole.NODE;
            case LEAGUE_ONLY:
            case EVENTS:
                return role == LeagueRole.CORE;
            default:
                return false;
        }
    }

    public String getConfigValue() {
        return configValue;
    }

    @Override
    public String toString() {
        return configValue;
    }
}

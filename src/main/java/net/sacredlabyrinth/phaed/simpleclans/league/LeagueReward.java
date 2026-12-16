package net.sacredlabyrinth.phaed.simpleclans.league;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class LeagueReward {

    private final int position;
    private final List<String> description;

    public LeagueReward(int position, List<String> description) {
        this.position = position;
        this.description = Collections.unmodifiableList(new ArrayList<>(description));
    }

    public int getPosition() {
        return position;
    }

    public List<String> getDescription() {
        return description;
    }
}

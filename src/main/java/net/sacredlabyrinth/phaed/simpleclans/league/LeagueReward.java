package net.sacredlabyrinth.phaed.simpleclans.league;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class LeagueReward {

    private final int position;
    private final LeagueRewardTarget target;
    private final List<String> description;
    private final List<String> commands;

    public LeagueReward(int position, LeagueRewardTarget target, List<String> description, List<String> commands) {
        this.position = position;
        this.target = target;
        this.description = Collections.unmodifiableList(new ArrayList<>(description));
        this.commands = Collections.unmodifiableList(new ArrayList<>(commands));
    }

    public int getPosition() {
        return position;
    }

    public LeagueRewardTarget getTarget() {
        return target;
    }

    public List<String> getDescription() {
        return description;
    }

    public List<String> getCommands() {
        return commands;
    }
}

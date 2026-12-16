package net.sacredlabyrinth.phaed.simpleclans.sync.state;

import net.sacredlabyrinth.phaed.simpleclans.state.StateEvent;

@FunctionalInterface
public interface StateEventHandler {
    void onEvent(StateEvent event);
}

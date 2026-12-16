package net.sacredlabyrinth.phaed.simpleclans.proxy;

import net.sacredlabyrinth.phaed.simpleclans.VoteResult;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

public final class NetworkPromoteVoteResult {

    private final NetworkPromoteRequest request;
    private final Map<String, VoteResult> votes;
    private final boolean accepted;
    private final boolean ready;

    public NetworkPromoteVoteResult(NetworkPromoteRequest request, Map<String, VoteResult> votes,
                                    boolean accepted, boolean ready) {
        this.request = request;
        this.votes = Collections.unmodifiableMap(new HashMap<>(votes));
        this.accepted = accepted;
        this.ready = ready;
    }

    public NetworkPromoteRequest getRequest() { return request; }
    public Map<String, VoteResult> getVotes() { return votes; }
    public boolean isAccepted() { return accepted; }
    public boolean isReady() { return ready; }
}

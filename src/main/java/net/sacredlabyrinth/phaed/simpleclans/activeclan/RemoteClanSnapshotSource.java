package net.sacredlabyrinth.phaed.simpleclans.activeclan;

import net.sacredlabyrinth.phaed.simpleclans.state.ClanStateSnapshot;

import java.util.concurrent.CompletionStage;

public interface RemoteClanSnapshotSource {

    CompletionStage<ClanStateSnapshot> loadClanSnapshot(String groupId, long clanId);
}

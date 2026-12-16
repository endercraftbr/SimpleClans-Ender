package net.sacredlabyrinth.phaed.simpleclans.state;

import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import org.jetbrains.annotations.NotNull;

/**
 * Bukkit-thread projection adapter delegating to {@link ClanManager}.
 */
public final class BukkitClanStateProjection implements ClanStateProjection {

    private final ClanManager clanManager;

    public BukkitClanStateProjection(@NotNull ClanManager clanManager) {
        this.clanManager = clanManager;
    }

    @Override
    public long versionOf(StateAggregate aggregate) {
        return clanManager.versionOf(aggregate);
    }

    @Override
    public void replace(ClanStateSnapshot snapshot) {
        clanManager.replaceClanFromSnapshot(snapshot);
    }

    @Override
    public void replace(PlayerStateSnapshot snapshot) {
        clanManager.applyPlayerSnapshot(snapshot);
    }

    @Override
    public void delete(StateAggregate aggregate, long version) {
        clanManager.deleteAggregate(aggregate, version);
    }

    public void seedVersion(StateAggregate aggregate, long version) {
        clanManager.seedAppliedVersion(aggregate, version);
    }
}

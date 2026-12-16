package net.sacredlabyrinth.phaed.simpleclans.managers;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import org.junit.jupiter.api.Test;

import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class ClanPlayerMultiInstanceConsistencyTest {

    @Test
    void replacingReloadedPlayerRemovesGhostFromPreviousRoster() {
        ClanManager manager = new ClanManager();
        UUID uuid = UUID.randomUUID();
        Clan oldClan = clan("TENK");
        ClanPlayer old = player(uuid, "Sepharoth", oldClan, 0);
        oldClan.importMember(old);
        manager.importClan(oldClan);
        manager.importClanPlayer(old);

        ClanPlayer reloaded = player(uuid, "Sepharoth", null, 1);
        manager.replaceClanPlayer(reloaded);

        assertFalse(oldClan.isMember(uuid));
        assertSame(reloaded, manager.getAnyClanPlayer(uuid));
    }

    @Test
    void deletingPlayerSnapshotRemovesItFromClanRoster() {
        ClanManager manager = new ClanManager();
        UUID uuid = UUID.randomUUID();
        Clan clan = clan("TENK");
        ClanPlayer player = player(uuid, "Sepharoth", clan, 1);
        clan.importMember(player);
        manager.importClan(clan);
        manager.importClanPlayer(player);

        manager.deleteClanPlayerFromMemory(uuid);

        assertFalse(clan.isMember(uuid));
        assertNull(manager.getAnyClanPlayer(uuid));
    }

    private ClanPlayer player(UUID uuid, String name, Clan clan, long version) {
        ClanPlayer player = new ClanPlayer();
        player.setUniqueId(uuid);
        player.setName(name);
        player.setLocale(Locale.ENGLISH);
        player.setClan(clan);
        player.setStateVersion(version);
        return player;
    }

    private Clan clan(String tag) {
        Clan clan = new Clan();
        clan.setTag(tag);
        clan.setColorTag(tag);
        clan.setName(tag);
        return clan;
    }
}

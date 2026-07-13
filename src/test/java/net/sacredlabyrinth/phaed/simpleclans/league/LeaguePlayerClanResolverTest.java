package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.ClanPlayer;
import net.sacredlabyrinth.phaed.simpleclans.managers.ClanManager;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LeaguePlayerClanResolverTest {

    @Test
    void resolvesOfflineClanMemberByUuidCache() {
        ClanManager clanManager = mock(ClanManager.class);
        Clan clan = mock(Clan.class);
        ClanPlayer clanPlayer = new ClanPlayer();
        clanPlayer.setUniqueId(UUID.randomUUID());
        clanPlayer.setName("Steve");
        clanPlayer.setClan(clan);

        when(clanManager.getClanPlayer("Steve")).thenReturn(clanPlayer);

        ClanPlayer resolved = LeaguePlayerClanResolver.resolveFromMemory(clanManager, "Steve");

        assertNotNull(resolved);
        assertNotNull(resolved.getClan());
    }

    @Test
    void resolvesOfflineClanMemberByNameCache() {
        ClanManager clanManager = mock(ClanManager.class);
        Clan clan = mock(Clan.class);
        ClanPlayer clanPlayer = new ClanPlayer();
        clanPlayer.setUniqueId(UUID.randomUUID());
        clanPlayer.setName("Alex");
        clanPlayer.setClan(clan);

        when(clanManager.getClanPlayer("Alex")).thenReturn(null);
        when(clanManager.getAnyClanPlayer("Alex")).thenReturn(clanPlayer);

        ClanPlayer resolved = LeaguePlayerClanResolver.resolveFromMemory(clanManager, "Alex");

        assertNotNull(resolved);
        assertNotNull(resolved.getClan());
    }

    @Test
    void returnsPlayerWithoutClanWhenNotMember() {
        ClanManager clanManager = mock(ClanManager.class);
        ClanPlayer clanPlayer = new ClanPlayer();
        clanPlayer.setUniqueId(UUID.randomUUID());
        clanPlayer.setName("Lonely");

        when(clanManager.getClanPlayer("Lonely")).thenReturn(null);
        when(clanManager.getAnyClanPlayer("Lonely")).thenReturn(clanPlayer);

        ClanPlayer resolved = LeaguePlayerClanResolver.resolveFromMemory(clanManager, "Lonely");

        assertNotNull(resolved);
        assertNull(resolved.getClan());
    }

    @Test
    void returnsNullWhenPlayerNotFoundInMemory() {
        ClanManager clanManager = mock(ClanManager.class);

        when(clanManager.getClanPlayer("Unknown")).thenReturn(null);
        when(clanManager.getAnyClanPlayer("Unknown")).thenReturn(null);

        ClanPlayer resolved = LeaguePlayerClanResolver.resolveFromMemory(clanManager, "Unknown");

        assertNull(resolved);
    }
}

package net.sacredlabyrinth.phaed.simpleclans;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ClanLeaderNamePlaceholderTest {

    @Test
    void getFirstLeaderNameReturnsFirstLeaderWhenMultipleExist() {
        Clan clan = new Clan();
        ClanPlayer firstLeader = new ClanPlayer();
        firstLeader.setName("Alpha");
        firstLeader.setLeader(true);
        clan.importMember(firstLeader);

        ClanPlayer secondLeader = new ClanPlayer();
        secondLeader.setName("Beta");
        secondLeader.setLeader(true);
        clan.importMember(secondLeader);

        assertEquals("Alpha", clan.getFirstLeaderName());
    }

    @Test
    void getFirstLeaderNameReturnsEmptyWhenNoLeaders() {
        Clan clan = new Clan();
        ClanPlayer member = new ClanPlayer();
        member.setName("Member");
        clan.importMember(member);

        assertEquals("", clan.getFirstLeaderName());
    }
}

package net.sacredlabyrinth.phaed.simpleclans;

import net.sacredlabyrinth.phaed.simpleclans.events.ClanBalanceUpdateEvent;
import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import net.sacredlabyrinth.phaed.simpleclans.loggers.BankLogger;
import net.sacredlabyrinth.phaed.simpleclans.loggers.BankOperator;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import java.util.Collections;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Every public domain mutator on a mirrored {@link Clan} must fail fast with
 * {@link UnsupportedOperationException} before touching storage, economy or Bukkit.
 */
class ClanMirrorMutationGuardTest {

    private Clan mirror() {
        return MirrorClanFactory.create(new LeagueClanRef("survival", 5, "ALPHA", "Alpha"));
    }

    private void assertGuarded(Executable executable) {
        assertThrows(UnsupportedOperationException.class, executable);
    }

    @Test
    void balanceMutatorsAreGuarded() {
        Clan clan = mirror();
        assertGuarded(() -> clan.deposit(10d, (Player) null));
        assertGuarded(() -> clan.deposit((BankOperator) null, (ClanBalanceUpdateEvent.Cause) null, 10d));
        assertGuarded(() -> clan.deposit((BankOperator) null, (ClanBalanceUpdateEvent.Cause) null, 10d, true));
        assertGuarded(() -> clan.withdraw(10d, (Player) null));
        assertGuarded(() -> clan.withdraw((BankOperator) null, (ClanBalanceUpdateEvent.Cause) null, 10d));
        assertGuarded(() -> clan.setBalance((BankOperator) null, (ClanBalanceUpdateEvent.Cause) null,
                (BankLogger.Operation) null, 10d));
    }

    @Test
    void nameDescriptionAndTagMutatorsAreGuarded() {
        Clan clan = mirror();
        assertGuarded(() -> clan.setName("x"));
        assertGuarded(() -> clan.setDescription("x"));
        assertGuarded(() -> clan.setTag("x"));
        assertGuarded(() -> clan.setColorTag("x"));
        assertGuarded(() -> clan.changeClanTag("x"));
    }

    @Test
    void feeMutatorsAreGuarded() {
        Clan clan = mirror();
        assertGuarded(() -> clan.setMemberFee(5d));
        assertGuarded(() -> clan.setMemberFeeEnabled(true));
    }

    @Test
    void timestampMutatorsAreGuarded() {
        Clan clan = mirror();
        assertGuarded(clan::updateLastUsed);
        assertGuarded(() -> clan.setLastUsed(1L));
        assertGuarded(() -> clan.setFounded(1L));
    }

    @Test
    void friendlyFireMutatorIsGuarded() {
        Clan clan = mirror();
        assertGuarded(() -> clan.setFriendlyFire(true));
    }

    @Test
    void bulletinBoardMutatorsAreGuarded() {
        Clan clan = mirror();
        assertGuarded(() -> clan.addBb("msg"));
        assertGuarded(() -> clan.addBb("msg", true));
        assertGuarded(() -> clan.addBb("announcer", "msg"));
        assertGuarded(() -> clan.addBb("announcer", "msg", true));
        assertGuarded(() -> clan.addBbWithoutSaving("msg"));
        assertGuarded(() -> clan.setBb(Collections.emptyList()));
        assertGuarded(clan::clearBb);
        assertGuarded(() -> clan.setPackedBb("a|b"));
    }

    @Test
    void rosterMutatorsAreGuarded() {
        Clan clan = mirror();
        assertGuarded(() -> clan.importMember(null));
        assertGuarded(() -> clan.removeMember(UUID.randomUUID()));
        assertGuarded(() -> clan.addPlayerToClan(null));
        assertGuarded(() -> clan.removePlayerFromClan(UUID.randomUUID()));
        assertGuarded(() -> clan.removePlayerFromClan("player"));
    }

    @Test
    void promoteAndDemoteAreGuarded() {
        Clan clan = mirror();
        assertGuarded(() -> clan.promote(UUID.randomUUID()));
        assertGuarded(() -> clan.promote("player"));
        assertGuarded(() -> clan.demote(UUID.randomUUID()));
        assertGuarded(() -> clan.demote("player"));
    }

    @Test
    void allyRivalAndWarMutatorsAreGuarded() {
        Clan clan = mirror();
        assertGuarded(() -> clan.addAlly((Clan) null));
        assertGuarded(() -> clan.removeAlly((Clan) null));
        assertGuarded(() -> clan.addRival((Clan) null));
        assertGuarded(() -> clan.removeRival((Clan) null));
        assertGuarded(() -> clan.addWarringClan((Clan) null));
        assertGuarded(() -> clan.addWarringClan(null, null));
        assertGuarded(() -> clan.removeWarringClan(null));
        assertGuarded(clan::validateWarring);
        assertGuarded(() -> clan.setPackedAllies("a|b"));
        assertGuarded(() -> clan.setPackedRivals("a|b"));
    }

    @Test
    void verifyAndPermanentMutatorsAreGuarded() {
        Clan clan = mirror();
        assertGuarded(() -> clan.setVerified(true));
        assertGuarded(clan::verifyClan);
        assertGuarded(() -> clan.setPermanent(true));
    }

    @Test
    void capeAndBannerMutatorsAreGuarded() {
        Clan clan = mirror();
        assertGuarded(() -> clan.setCapeUrl("http://x"));
        assertGuarded(() -> clan.setBanner(null));
    }

    @Test
    void homeMutatorIsGuarded() {
        Clan clan = mirror();
        assertGuarded(() -> clan.setHomeLocation(null));
    }

    @Test
    void ranksMutatorsAreGuarded() {
        Clan clan = mirror();
        assertGuarded(() -> clan.createRank("x"));
        assertGuarded(() -> clan.deleteRank("x"));
        assertGuarded(() -> clan.setRanks(null));
        assertGuarded(() -> clan.setDefaultRank("x"));
    }

    @Test
    void flagMutatorsAreGuarded() {
        Clan clan = mirror();
        assertGuarded(() -> clan.setFlags("{}"));
        assertGuarded(() -> clan.setAllowWithdraw(true));
        assertGuarded(() -> clan.setAllowDeposit(true));
    }

    @Test
    void disbandIsGuarded() {
        Clan clan = mirror();
        assertGuarded(clan::disband);
        assertGuarded(() -> clan.disband(null, true, false));
    }
}

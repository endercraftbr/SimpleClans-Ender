package net.sacredlabyrinth.phaed.simpleclans.economy;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.EconomyResponse;
import net.sacredlabyrinth.phaed.simpleclans.events.ClanBalanceUpdateEvent;
import net.sacredlabyrinth.phaed.simpleclans.loggers.BankLogger;
import net.sacredlabyrinth.phaed.simpleclans.loggers.BankOperator;
import net.sacredlabyrinth.phaed.simpleclans.managers.PermissionsManager;
import org.bukkit.OfflinePlayer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClanBankServiceTest {

    private PermissionsManager permissions;
    private EconomyStorage storage;
    private Clan clan;
    private OfflinePlayer player;
    private ClanBankService service;

    @BeforeEach
    void setUp() {
        permissions = mock(PermissionsManager.class);
        storage = mock(EconomyStorage.class);
        clan = mock(Clan.class);
        player = mock(OfflinePlayer.class);
        service = new ClanBankService(permissions, storage, () -> "survival", Logger.getLogger("test"));

        when(clan.getTag()).thenReturn("TEST");
        when(storage.insertLedgerOperation(any(BankLedgerRecord.class))).thenReturn(true);
        when(storage.getLedgerOperation(any())).thenReturn(Optional.empty());
        when(storage.getBalance("TEST", "survival")).thenReturn(OptionalDouble.of(100));
    }

    @Test
    void depositChargesVaultBeforeCreditingClan() {
        when(permissions.playerHasMoney(player, 50)).thenReturn(true);
        when(permissions.chargePlayer(player, 50)).thenReturn(true);
        when(clan.deposit(any(BankOperator.class), eq(ClanBalanceUpdateEvent.Cause.COMMAND), eq(50.0)))
                .thenReturn(EconomyResponse.SUCCESS);

        BankServiceResult result = service.depositFromPlayer("op-deposit", player, clan,
                new BankOperator("Alice", 100), ClanBalanceUpdateEvent.Cause.COMMAND, 50);

        assertEquals(EconomyResponse.SUCCESS, result.getResponse());
        verify(permissions).chargePlayer(player, 50);
        verify(clan).deposit(any(BankOperator.class), eq(ClanBalanceUpdateEvent.Cause.COMMAND), eq(50.0));
        verify(storage).updateLedgerState("op-deposit", BankLedgerState.VAULT_APPLIED, null);
        verify(storage).updateLedgerState("op-deposit", BankLedgerState.CLAN_APPLIED, null);
        verify(storage).updateLedgerState("op-deposit", BankLedgerState.COMPLETED, null);
    }

    @Test
    void depositDoesNotCreditClanWhenVaultDeclines() {
        when(permissions.playerHasMoney(player, 50)).thenReturn(true);
        when(permissions.chargePlayer(player, 50)).thenReturn(false);

        BankServiceResult result = service.depositFromPlayer("op-decline", player, clan,
                new BankOperator("Alice", 100), ClanBalanceUpdateEvent.Cause.COMMAND, 50);

        assertEquals(EconomyResponse.NOT_ENOUGH_MONEY, result.getResponse());
        verify(clan, never()).deposit(any(BankOperator.class), any(), anyDouble());
        verify(storage).updateLedgerState("op-decline", BankLedgerState.FAILED, "vault withdraw declined");
    }

    @Test
    void withdrawRollsBackClanByDeltaWhenVaultGrantFails() {
        when(clan.withdraw(any(BankOperator.class), eq(ClanBalanceUpdateEvent.Cause.COMMAND), eq(40.0)))
                .thenReturn(EconomyResponse.SUCCESS);
        when(permissions.grantPlayer(player, 40)).thenReturn(false);
        when(clan.deposit(any(BankOperator.class), eq(ClanBalanceUpdateEvent.Cause.REVERT), eq(40.0)))
                .thenReturn(EconomyResponse.SUCCESS);

        BankServiceResult result = service.withdrawToPlayer("op-withdraw", player, clan,
                new BankOperator("Alice", 100), ClanBalanceUpdateEvent.Cause.COMMAND, 40);

        assertEquals(EconomyResponse.CANCELLED, result.getResponse());
        verify(clan).withdraw(any(BankOperator.class), eq(ClanBalanceUpdateEvent.Cause.COMMAND), eq(40.0));
        verify(permissions).grantPlayer(player, 40);
        verify(clan).deposit(any(BankOperator.class), eq(ClanBalanceUpdateEvent.Cause.REVERT), eq(40.0));
        verify(storage, never()).setBalance(any(), any(), anyDouble());
        verify(storage).updateLedgerState("op-withdraw", BankLedgerState.CLAN_APPLIED, null);
        verify(storage).updateLedgerState("op-withdraw", BankLedgerState.FAILED, "vault deposit declined; clan debit reverted");
    }

    @Test
    void duplicateOperationDoesNotApplyAgain() {
        Instant now = Instant.now();
        when(storage.insertLedgerOperation(any(BankLedgerRecord.class))).thenReturn(false);
        when(storage.getLedgerOperation("op-existing")).thenReturn(Optional.of(new BankLedgerRecord(
                "op-existing", "TEST", "survival", "Alice", BankLogger.Operation.DEPOSIT,
                ClanBalanceUpdateEvent.Cause.COMMAND, 50, BankLedgerState.COMPLETED, null, now, now)));

        BankServiceResult result = service.depositFromPlayer("op-existing", player, clan,
                new BankOperator("Alice", 100), ClanBalanceUpdateEvent.Cause.COMMAND, 50);

        assertEquals(EconomyResponse.SUCCESS, result.getResponse());
        verify(permissions, never()).chargePlayer(any(), anyDouble());
        verify(clan, never()).deposit(any(BankOperator.class), any(), anyDouble());
    }
}

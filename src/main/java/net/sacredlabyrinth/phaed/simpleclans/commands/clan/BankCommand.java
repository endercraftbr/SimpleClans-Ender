package net.sacredlabyrinth.phaed.simpleclans.commands.clan;

import co.aikar.commands.BaseCommand;
import co.aikar.commands.annotation.*;
import net.sacredlabyrinth.phaed.simpleclans.ChatBlock;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.EconomyResponse;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.economy.BankServiceResult;
import net.sacredlabyrinth.phaed.simpleclans.economy.ClanBankService;
import net.sacredlabyrinth.phaed.simpleclans.events.BankDepositEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.BankWithdrawEvent;
import net.sacredlabyrinth.phaed.simpleclans.loggers.BankOperator;
import net.sacredlabyrinth.phaed.simpleclans.managers.PermissionsManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.frames.BankHistoryFrame;
import net.sacredlabyrinth.phaed.simpleclans.utils.CurrencyFormat;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.ECONOMY_MAX_BANK_BALANCE;
import static net.sacredlabyrinth.phaed.simpleclans.events.ClanBalanceUpdateEvent.Cause.COMMAND;

@CommandAlias("%clan")
@Subcommand("%bank")
@Conditions("%basic_conditions|economy|verified")
public class BankCommand extends BaseCommand {
    @Dependency
    private PermissionsManager permissions;
    @Dependency
    private SettingsManager settings;

    @Subcommand("%status")
    @CommandPermission("simpleclans.member.bank")
    @Conditions("rank:name=BANK_BALANCE")
    @Description("{@@command.description.bank.status}")
    public void bankStatus(Player player, Clan clan) {
        double balance = SimpleClans.getInstance().getStorageManager().getLiveClanBalance(clan);
        player.sendMessage(lang("clan.balance", player, CurrencyFormat.format(balance)));
    }

    @Subcommand("%history")
    @CommandPermission("simpleclans.member.bank")
    @Conditions("rank:name=BANK_BALANCE")
    @Description("{@@command.description.bank.history}")
    public void bankHistory(Player player, Clan clan) {
        InventoryDrawer.open(new BankHistoryFrame(null, player, clan));
    }

    @Subcommand("%withdraw %all")
    @CommandPermission("simpleclans.member.bank")
    @Conditions("rank:name=BANK_WITHDRAW")
    @Description("{@@command.description.bank.withdraw.all}")
    public void bankWithdraw(Player player, Clan clan) {
        processWithdraw(player, clan, SimpleClans.getInstance().getStorageManager().getLiveClanBalance(clan));
    }

    @Subcommand("%withdraw")
    @CommandPermission("simpleclans.member.bank")
    @Conditions("rank:name=BANK_WITHDRAW")
    @Description("{@@command.description.bank.withdraw.amount}")
    public void bankWithdraw(Player player, Clan clan, double amount) {
        processWithdraw(player, clan, amount);
    }

    private void processWithdraw(Player player, Clan clan, double amount) {
        if (!clan.isAllowWithdraw()) {
            String message = getCurrentCommandManager().getCommandReplacements()
                    .replace(lang("withdraw.not.allowed", player));
            ChatBlock.sendMessage(player, message);
            return;
        }
        amount = Math.abs(amount);
        /*
            TODO: Remove at SimpleClans 3.0
         */
        BankWithdrawEvent event = new BankWithdrawEvent(player, clan, amount);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }
        /*
         * ——————————————————————————————————
         */
        BankOperator operator = new BankOperator(player, permissions.playerGetMoney(player));
        ClanBankService bankService = SimpleClans.getInstance().getClanBankService();
        BankServiceResult result = bankService.withdrawToPlayer(bankService.newOperationId(), player, clan,
                operator, COMMAND, amount);
        switch (result.getResponse()) {
            case SUCCESS:
                player.sendMessage(lang("player.clan.withdraw", player, CurrencyFormat.format(result.getAmount())));
                clan.addBb(player.getName(), lang("bb.clan.withdraw", CurrencyFormat.format(result.getAmount()), player.getName()));
                break;
            case NOT_ENOUGH_BALANCE:
                player.sendMessage(lang("clan.bank.not.enough.money", player));
                break;
            case CANCELLED:
                player.sendMessage(lang("clan.bank.not.enough.money", player));
                break;
            default:
                break;
        }
    }

    @Subcommand("%deposit %all")
    @CommandPermission("simpleclans.member.bank")
    @Conditions("rank:name=BANK_DEPOSIT")
    @Description("{@@command.description.bank.deposit.all}")
    public void bankDeposit(Player player, Clan clan) {
        processDeposit(player, clan, permissions.playerGetMoney(player));
    }

    @Subcommand("%deposit")
    @CommandPermission("simpleclans.member.bank")
    @Conditions("rank:name=BANK_DEPOSIT")
    @Description("{@@command.description.bank.deposit.amount}")
    public void bankDeposit(Player player, Clan clan, double amount) {
        processDeposit(player, clan, amount);
    }

    private void processDeposit(Player player, Clan clan, double amount) {
        if (!clan.isAllowDeposit()) {
            String message = getCurrentCommandManager().getCommandReplacements()
                    .replace(lang("deposit.not.allowed", player));
            ChatBlock.sendMessage(player, message);
            return;
        }
        amount = Math.abs(amount);

        /*
            TODO: Remove at SimpleClans 3.0
         */
        BankDepositEvent event = new BankDepositEvent(player, clan, amount);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }
        /*
         * ——————————————————————————————————
         */

        double requestedAmount = amount;
        BankOperator operator = new BankOperator(player, permissions.playerGetMoney(player));
        ClanBankService bankService = SimpleClans.getInstance().getClanBankService();
        BankServiceResult result = bankService.depositFromPlayer(bankService.newOperationId(), player, clan,
                operator, COMMAND, amount);
        EconomyResponse response = result.getResponse();
        if (response == EconomyResponse.NOT_ENOUGH_MONEY) {
            player.sendMessage(lang("not.sufficient.money", player, CurrencyFormat.format(amount)));
            return;
        }
        if (response == EconomyResponse.MAX_BANK_BALANCE) {
            player.sendMessage(lang("clan.bank.max.balance.reached", player,
                    CurrencyFormat.format(settings.getDouble(ECONOMY_MAX_BANK_BALANCE))));
            return;
        }
        if (response == EconomyResponse.SUCCESS) {
            double deposited = result.getAmount();
            player.sendMessage(lang("player.clan.deposit", player, CurrencyFormat.format(deposited)));
            clan.addBb(player.getName(), lang("bb.clan.deposit", CurrencyFormat.format(deposited), player.getName()));
            if (deposited + 0.001 < requestedAmount) {
                player.sendMessage(lang("clan.bank.partial.deposit", player,
                        CurrencyFormat.format(deposited),
                        CurrencyFormat.format(settings.getDouble(ECONOMY_MAX_BANK_BALANCE))));
            }
        }
    }
}

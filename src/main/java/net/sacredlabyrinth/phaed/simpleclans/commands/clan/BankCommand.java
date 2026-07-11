package net.sacredlabyrinth.phaed.simpleclans.commands.clan;

import co.aikar.commands.BaseCommand;
import co.aikar.commands.annotation.*;
import net.sacredlabyrinth.phaed.simpleclans.ChatBlock;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.EconomyResponse;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.events.BankDepositEvent;
import net.sacredlabyrinth.phaed.simpleclans.events.BankWithdrawEvent;
import net.sacredlabyrinth.phaed.simpleclans.loggers.BankLogger;
import net.sacredlabyrinth.phaed.simpleclans.loggers.BankOperator;
import net.sacredlabyrinth.phaed.simpleclans.managers.PermissionsManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.frames.BankHistoryFrame;
import net.sacredlabyrinth.phaed.simpleclans.utils.CurrencyFormat;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static net.sacredlabyrinth.phaed.simpleclans.events.ClanBalanceUpdateEvent.Cause.COMMAND;
import static net.sacredlabyrinth.phaed.simpleclans.events.ClanBalanceUpdateEvent.Cause.REVERT;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.ECONOMY_MAX_BANK_BALANCE;
import static org.bukkit.ChatColor.AQUA;
import static org.bukkit.ChatColor.RED;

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
        player.sendMessage(AQUA + lang("clan.balance", player, clan.getBalanceFormatted()));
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
        processWithdraw(player, clan, clan.getBalance());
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
            ChatBlock.sendMessage(player, RED + message);
            return;
        }
        amount = Math.abs(amount);
        BankWithdrawEvent event = new BankWithdrawEvent(player, clan, amount);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }
        BankOperator operator = new BankOperator(player, permissions.playerGetMoney(player));
        switch (clan.withdraw(operator, COMMAND, amount)) {
            case SUCCESS:
                if (permissions.grantPlayer(player, amount)) {
                    player.sendMessage(AQUA + lang("player.clan.withdraw", player, CurrencyFormat.format(amount)));
                    clan.addBb(player.getName(), lang("bb.clan.withdraw", CurrencyFormat.format(amount), player.getName()));
                } else {
                    clan.setBalance(operator, REVERT, BankLogger.Operation.WITHDRAW, clan.getBalance() + amount);
                }
                break;
            case NOT_ENOUGH_BALANCE:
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
            ChatBlock.sendMessage(player, RED + message);
            return;
        }
        amount = Math.abs(amount);

        BankDepositEvent event = new BankDepositEvent(player, clan, amount);
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }

        if (!permissions.playerHasMoney(player, amount)) {
            player.sendMessage(AQUA + lang("not.sufficient.money", player, CurrencyFormat.format(amount)));
            return;
        }
        double requestedAmount = amount;
        double balanceBefore = clan.getBalance();
        BankOperator operator = new BankOperator(player, permissions.playerGetMoney(player));
        EconomyResponse response = clan.deposit(operator, COMMAND, amount);
        if (response == EconomyResponse.MAX_BANK_BALANCE) {
            player.sendMessage(lang("clan.bank.max.balance.reached", player,
                    CurrencyFormat.format(settings.getDouble(ECONOMY_MAX_BANK_BALANCE))));
            return;
        }
        if (response == EconomyResponse.SUCCESS) {
            double deposited = clan.getBalance() - balanceBefore;
            if (permissions.chargePlayer(player, deposited)) {
                player.sendMessage(AQUA + lang("player.clan.deposit", player, CurrencyFormat.format(deposited)));
                clan.addBb(player.getName(), lang("bb.clan.deposit", CurrencyFormat.format(deposited), player.getName()));
                if (deposited + 0.001 < requestedAmount) {
                    player.sendMessage(lang("clan.bank.partial.deposit", player,
                            CurrencyFormat.format(deposited),
                            CurrencyFormat.format(settings.getDouble(ECONOMY_MAX_BANK_BALANCE))));
                }
            } else {
                clan.setBalance(operator, REVERT, BankLogger.Operation.DEPOSIT, balanceBefore);
            }
        }
    }
}

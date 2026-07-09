package net.sacredlabyrinth.phaed.simpleclans.commands.staff;

import co.aikar.commands.BaseCommand;
import co.aikar.commands.annotation.*;
import net.sacredlabyrinth.phaed.simpleclans.ChatBlock;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.EconomyResponse;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.commands.ClanInput;
import net.sacredlabyrinth.phaed.simpleclans.economy.ClanBankService;
import net.sacredlabyrinth.phaed.simpleclans.events.ClanBalanceUpdateEvent;
import net.sacredlabyrinth.phaed.simpleclans.loggers.BankOperator;
import net.sacredlabyrinth.phaed.simpleclans.managers.PermissionsManager;
import net.sacredlabyrinth.phaed.simpleclans.utils.CurrencyFormat;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

@CommandAlias("%clan")
@Conditions("%basic_conditions")
@Subcommand("%admin %bank")
public class BankCommand extends BaseCommand {

    @Dependency
    private PermissionsManager permissions;

    @Subcommand("%status")
    @CommandPermission("simpleclans.admin.bank.status")
    @CommandCompletion("@clans")
    @Description("{@@command.description.bank.admin.status}")
    public void status(CommandSender sender, @Name("clan") ClanInput clanInput) {
        Clan clan = clanInput.getClan();
        double balance = SimpleClans.getInstance().getStorageManager().getLiveClanBalance(clan);
        ChatBlock.sendMessage(sender, lang("clan.admin.balance", sender, clan.getName(), CurrencyFormat.format(balance)));
    }

    @Subcommand("%take")
    @CommandPermission("simpleclans.admin.bank.take")
    @CommandCompletion("@clans")
    @Description("{@@command.description.bank.admin.take}")
    public void take(CommandSender sender, @Name("clan") ClanInput clanInput, @Name("amount") double amount) {
        Clan clan = clanInput.getClan();
        amount = Math.abs(amount);
        BankOperator operator = new BankOperator(sender, sender instanceof Player ? permissions.playerGetMoney((Player) sender) : 0);

        ClanBankService bankService = SimpleClans.getInstance().getClanBankService();
        EconomyResponse economyResponse = bankService.withdrawFromClan(bankService.newOperationId(), clan, operator,
                ClanBalanceUpdateEvent.Cause.COMMAND, amount).getResponse();
        switch (economyResponse) {
            case SUCCESS:
                ChatBlock.sendMessage(sender, lang("clan.admin.take", sender, CurrencyFormat.format(amount), clan.getName()));
                clan.addBb(sender.getName(), lang("bb.clan.take", sender, CurrencyFormat.format(amount), sender.getName()));
                break;
            case NOT_ENOUGH_BALANCE:
                sender.sendMessage(lang("clan.admin.bank.not.enough.money", sender, clan.getName()));
                break;
        }
    }

    @Subcommand("%give")
    @CommandPermission("simpleclans.admin.bank.give")
    @CommandCompletion("@clans")
    @Description("{@@command.description.bank.admin.give}")
    public void give(CommandSender sender, @Name("clan") ClanInput clanInput, @Name("amount") double amount) {
        Clan clan = clanInput.getClan();
        amount = Math.abs(amount);
        BankOperator operator = new BankOperator(sender, sender instanceof Player ? permissions.playerGetMoney((Player) sender) : 0);

        ClanBankService bankService = SimpleClans.getInstance().getClanBankService();
        EconomyResponse economyResponse = bankService.depositToClan(bankService.newOperationId(), clan, operator,
                ClanBalanceUpdateEvent.Cause.COMMAND, amount, false).getResponse();
        if (economyResponse == EconomyResponse.SUCCESS) {
            ChatBlock.sendMessage(sender, lang("clan.admin.give", sender, CurrencyFormat.format(amount), clan.getName()));
            clan.addBb(sender.getName(), lang("bb.clan.give", sender, CurrencyFormat.format(amount), sender.getName()));
        }
    }

    @Subcommand("%set")
    @CommandPermission("simpleclans.admin.bank.set")
    @CommandCompletion("@clans")
    @Description("{@@command.description.bank.admin.set}")
    public void set(CommandSender sender, @Name("clan") ClanInput clanInput, @Name("amount") double amount) {
        Clan clan = clanInput.getClan();
        amount = Math.abs(amount);
        BankOperator operator = new BankOperator(sender, sender instanceof Player ? permissions.playerGetMoney((Player) sender) : 0);

        ClanBankService bankService = SimpleClans.getInstance().getClanBankService();
        EconomyResponse response = bankService.setClanBalance(bankService.newOperationId(), clan, operator,
                ClanBalanceUpdateEvent.Cause.COMMAND, amount).getResponse();
        if (response == EconomyResponse.SUCCESS) {
            ChatBlock.sendMessage(sender, lang("clan.admin.set", sender, clan.getName(), CurrencyFormat.format(amount)));
            clan.addBb(sender.getName(), lang("bb.clan.set", sender, CurrencyFormat.format(amount), sender.getName()));
        }
    }
}

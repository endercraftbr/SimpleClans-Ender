package net.sacredlabyrinth.phaed.simpleclans.tasks;

import net.sacredlabyrinth.phaed.simpleclans.*;
import net.sacredlabyrinth.phaed.simpleclans.economy.BankServiceResult;
import net.sacredlabyrinth.phaed.simpleclans.economy.EconomyClaimResult;
import net.sacredlabyrinth.phaed.simpleclans.economy.EconomyStorage;
import net.sacredlabyrinth.phaed.simpleclans.economy.EconomyTaskType;
import net.sacredlabyrinth.phaed.simpleclans.loggers.BankOperator;
import net.sacredlabyrinth.phaed.simpleclans.managers.PermissionsManager;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.utils.CurrencyFormat;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.scheduler.BukkitRunnable;

import java.time.LocalDate;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static net.sacredlabyrinth.phaed.simpleclans.events.ClanBalanceUpdateEvent.Cause;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.TASKS_COLLECT_FEE_HOUR;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.TASKS_COLLECT_FEE_MINUTE;
import static org.bukkit.ChatColor.AQUA;

/**
 *
 * @author roinujnosde
 */
public class CollectFeeTask extends BukkitRunnable {
	private final SimpleClans plugin;
    
	public CollectFeeTask() {
		plugin = SimpleClans.getInstance();
	}
	
    /**
     * Starts the repetitive task
     */
    public void start() {
    	SettingsManager sm = plugin.getSettingsManager();
    	
    	int hour = sm.getInt(TASKS_COLLECT_FEE_HOUR);
    	int minute = sm.getInt(TASKS_COLLECT_FEE_MINUTE);
        long delay = Helper.getDelayTo(hour, minute);
        
        this.runTaskTimer(plugin, delay * 20, 86400 * 20);
    }
    
    /**
     * (used internally)
     */
    @Override
    public void run() {
        PermissionsManager pm = plugin.getPermissionsManager();
        String economyGroup = plugin.getSyncSettingsManager().getEconomyGroupId();
        LocalDate claimDate = LocalDate.now();
        for (Clan clan : plugin.getClanManager().getClans()) {
            final double memberFee = clan.getMemberFee();
            if (!clan.isMemberFeeEnabled() || memberFee <= 0) {
                continue;
            }

            for (ClanPlayer cp : clan.getFeePayers()) {
                String subjectKey = clan.getTag() + ":" + cp.getUniqueId();
                String operationId = "member-fee:" + economyGroup + ":" + claimDate + ":" + subjectKey;
                EconomyStorage economyStorage = plugin.getStorageManager().getEconomyStorage();
                if (economyStorage.hasClaim(economyGroup, EconomyTaskType.MEMBER_FEE, claimDate, subjectKey)) {
                    continue;
                }

                OfflinePlayer player = Bukkit.getOfflinePlayer(cp.getUniqueId());
                BankServiceResult result = plugin.getClanBankService().depositFromPlayer(operationId, player, clan,
                        new BankOperator(cp, pm.playerGetMoney(player)), Cause.MEMBER_FEE, memberFee);

                if (economyStorage.tryClaim(economyGroup, EconomyTaskType.MEMBER_FEE, claimDate, subjectKey)
                        != EconomyClaimResult.CLAIMED) {
                    continue;
                }

                if (result.getResponse() == EconomyResponse.SUCCESS) {
                    ChatBlock.sendMessage(cp, lang("fee.collected", cp, CurrencyFormat.format(memberFee)));
                } else if (result.getResponse() == EconomyResponse.NOT_ENOUGH_MONEY) {
                    if (clan.removePlayerFromClan(cp.getUniqueId())) {
                        clan.addBb(lang("bb.fee.player.kicked", cp.getName()));
                    } else {
                        plugin.getLogger().warning("Failed to remove player for unpaid fee: clan="
                                + clan.getTag() + " player=" + cp.getName());
                    }
                } else {
                    plugin.getLogger().warning("Member fee was not collected: operation_id=" + operationId
                            + " clan=" + clan.getTag() + " player=" + cp.getName()
                            + " response=" + result.getResponse());
                }
            }
        } 
    }
}

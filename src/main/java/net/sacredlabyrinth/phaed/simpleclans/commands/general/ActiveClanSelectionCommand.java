package net.sacredlabyrinth.phaed.simpleclans.commands.general;

import co.aikar.commands.BaseCommand;
import co.aikar.commands.annotation.CommandAlias;
import co.aikar.commands.annotation.CommandPermission;
import co.aikar.commands.annotation.Dependency;
import co.aikar.commands.annotation.Description;
import net.sacredlabyrinth.phaed.simpleclans.ChatBlock;
import net.sacredlabyrinth.phaed.simpleclans.activeclan.api.ActiveClanResult;
import net.sacredlabyrinth.phaed.simpleclans.activeclan.api.ActiveClanService;
import net.sacredlabyrinth.phaed.simpleclans.activeclan.api.ActiveClanStatus;
import org.bukkit.entity.Player;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

/**
 * Fixed alias {@code /clan-selecionar} for changing the active clan on the events runtime.
 */
@CommandAlias("clan-selecionar")
public class ActiveClanSelectionCommand extends BaseCommand {

    @Dependency
    private ActiveClanService activeClanService;

    @CommandPermission("simpleclans.anyone.activeclan.select")
    @Description("{@@command.description.active.clan.select}")
    public void select(Player player) {
        if (!activeClanService.canChangeSelection(player)) {
            ChatBlock.sendMessage(player, lang("active.clan.denied", player));
            return;
        }
        activeClanService.openSelectionMenu(player).whenComplete((result, error) -> {
            if (error != null) {
                ChatBlock.sendMessage(player, lang("active.clan.unavailable", player));
                return;
            }
            sendResult(player, result);
        });
    }

    private void sendResult(Player player, ActiveClanResult result) {
        if (result == null) {
            return;
        }
        ActiveClanStatus status = result.getStatus();
        switch (status) {
            case READY:
                String tag = result.getClanRef()
                        .map(ref -> ref.getClanTagSnapshot())
                        .orElse("?");
                ChatBlock.sendMessage(player, lang("active.clan.ready", player, tag));
                break;
            case NO_CLAN:
                ChatBlock.sendMessage(player, lang("active.clan.no.clan", player));
                break;
            case UNAVAILABLE:
                ChatBlock.sendMessage(player, lang("active.clan.unavailable", player));
                break;
            case DENIED:
                ChatBlock.sendMessage(player, lang("active.clan.denied", player));
                break;
            case CANCELLED:
                ChatBlock.sendMessage(player, lang("active.clan.cancelled", player));
                break;
            default:
                break;
        }
    }
}

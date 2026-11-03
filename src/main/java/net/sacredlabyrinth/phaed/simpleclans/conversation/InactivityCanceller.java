package net.sacredlabyrinth.phaed.simpleclans.conversation;

import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import net.md_5.bungee.api.chat.TextComponent;
import net.sacredlabyrinth.phaed.simpleclans.utils.Scheduler;
import org.bukkit.conversations.Conversation;
import org.bukkit.conversations.ConversationAbandonedEvent;
import org.bukkit.conversations.ConversationCanceller;
import org.bukkit.conversations.ConversationContext;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static org.bukkit.ChatColor.RED;

/**
 * Abandons a conversation after a period of inactivity.
 * <p>
 * Same behaviour as Bukkit's {@link org.bukkit.conversations.InactivityConversationCanceller}, which cannot be used
 * on Folia because it schedules its timer with the BukkitScheduler. The timer here runs on the scheduler of the
 * conversing player (or on the global region scheduler for other conversables).
 */
public class InactivityCanceller implements ConversationCanceller {

    private final Plugin plugin;
    private final int timeoutSeconds;
    private Conversation conversation;
    private volatile ScheduledTask task;

    /**
     * @param plugin         The owning plugin.
     * @param timeoutSeconds The number of seconds of inactivity to wait.
     */
    public InactivityCanceller(@NotNull Plugin plugin, int timeoutSeconds) {
        this.plugin = plugin;
        this.timeoutSeconds = timeoutSeconds;
    }

    @Override
    public void setConversation(@NotNull Conversation conversation) {
        this.conversation = conversation;
        startTimer();
    }

    @Override
    public boolean cancelBasedOnInput(@NotNull ConversationContext context, @NotNull String input) {
        // reset the inactivity timer
        stopTimer();
        startTimer();
        return false;
    }

    @Override
    @NotNull
    public ConversationCanceller clone() {
        return new InactivityCanceller(plugin, timeoutSeconds);
    }

    private void startTimer() {
        Conversation current = conversation;
        if (current == null) {
            return;
        }
        long delay = Math.max(1L, timeoutSeconds * 20L);
        Runnable check = () -> {
            if (current.getState() == Conversation.ConversationState.UNSTARTED) {
                startTimer();
            } else if (current.getState() == Conversation.ConversationState.STARTED) {
                cancelling(current);
                current.abandon(new ConversationAbandonedEvent(current, this));
            }
        };
        if (current.getForWhom() instanceof Player) {
            task = Scheduler.runForEntityLater(plugin, (Player) current.getForWhom(), check, delay);
        } else {
            task = Scheduler.runGlobalLater(plugin, check, delay);
        }
    }

    private void stopTimer() {
        ScheduledTask current = task;
        if (current != null) {
            current.cancel();
            task = null;
        }
    }

    protected void cancelling(@NotNull Conversation conversation) {
        Player forWhom = (Player) conversation.getForWhom();
        forWhom.spigot().sendMessage(new TextComponent(RED + lang("you.did.not.answer.in.time", forWhom)));
    }
}

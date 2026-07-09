package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.EconomyResponse;
import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import net.sacredlabyrinth.phaed.simpleclans.economy.BankTransactionRecord;
import net.sacredlabyrinth.phaed.simpleclans.events.ClanBalanceUpdateEvent;
import net.sacredlabyrinth.phaed.simpleclans.loggers.BankLogger;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryDrawer;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCComponent;
import net.sacredlabyrinth.phaed.simpleclans.ui.SCFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.HybridMenuFrame;
import net.sacredlabyrinth.phaed.simpleclans.ui.menus.MenuContext;
import net.sacredlabyrinth.phaed.simpleclans.utils.CurrencyFormat;
import net.sacredlabyrinth.phaed.simpleclans.utils.Paginator;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

public class BankHistoryFrame extends HybridMenuFrame {

    private static final DateTimeFormatter DISPLAY_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withLocale(Locale.getDefault());

    private final Clan clan;
    private final Paginator paginator;
    private final String economyGroup;

    public BankHistoryFrame(@NotNull SCFrame parent, @NotNull Player viewer, @NotNull Clan clan) {
        super(parent, viewer, "bank-history", createContext(viewer, clan));
        this.clan = clan;
        SimpleClans plugin = SimpleClans.getInstance();
        this.economyGroup = plugin.getSyncSettingsManager().getEconomyGroupId();
        int total = plugin.getStorageManager().getEconomyStorage()
                .countTransactions(clan.getTag(), economyGroup, EconomyResponse.SUCCESS);
        this.paginator = new Paginator(Components.LIST_PAGE_SIZE, total);
    }

    private static MenuContext createContext(@NotNull Player viewer, @NotNull Clan clan) {
        MenuContext menuContext = SimpleClans.getInstance().getMenuManager().createViewerContext(viewer);
        menuContext.setClan(clan);
        return menuContext;
    }

    @Override
    public void createComponents() {
        Components.addListControls(this, this::previousPage, this::nextPage, paginator, getViewer());

        List<BankTransactionRecord> transactions = SimpleClans.getInstance().getStorageManager().getEconomyStorage()
                .getTransactions(clan.getTag(), economyGroup, paginator.getMinIndex(),
                        Components.LIST_PAGE_SIZE, EconomyResponse.SUCCESS);

        if (transactions.isEmpty()) {
            SCComponent empty = menuManager.getComponentFactory()
                    .buildTemplate(menu(), "empty", 22, this, getViewer(), context);
            if (empty != null) {
                add(empty);
            }
            return;
        }

        for (int local = 0; local < transactions.size(); local++) {
            int globalIndex = paginator.getMinIndex() + local;
            int slot = Components.getListSlot(paginator, globalIndex);
            BankTransactionRecord transaction = transactions.get(local);
            MenuContext entryContext = context.copy();
            entryContext.putPlaceholder("tx_date", formatDate(transaction));
            entryContext.putPlaceholder("tx_operator", transaction.getOperatorName());
            entryContext.putPlaceholder("tx_operation", formatOperation(transaction.getOperation()));
            entryContext.putPlaceholder("tx_cause", formatCause(transaction.getCause()));
            entryContext.putPlaceholder("tx_amount", formatAmount(transaction));
            entryContext.putPlaceholder("tx_balance_before", CurrencyFormat.format(transaction.getBalanceBefore()));
            entryContext.putPlaceholder("tx_balance", CurrencyFormat.format(transaction.getBalanceAfter()));

            SCComponent component = menuManager.getComponentFactory()
                    .buildTemplate(menu(), templateIdFor(transaction.getOperation()), slot, this, getViewer(), entryContext);
            if (component == null) {
                continue;
            }
            add(component);
        }
    }

    @NotNull
    static String templateIdFor(@NotNull BankLogger.Operation operation) {
        return "history_entry_" + operation.name().toLowerCase(Locale.ROOT);
    }

    @NotNull
    private String formatDate(@NotNull BankTransactionRecord transaction) {
        return DISPLAY_FORMAT.format(transaction.getCreatedAt().atZone(ZoneId.systemDefault()));
    }

    @NotNull
    private String formatOperation(@NotNull BankLogger.Operation operation) {
        return lang("bank.tx.operation." + operation.name().toLowerCase(Locale.ROOT));
    }

    @NotNull
    private String formatCause(@NotNull ClanBalanceUpdateEvent.Cause cause) {
        return lang("bank.tx.cause." + cause.name().toLowerCase(Locale.ROOT));
    }

    @NotNull
    private String formatAmount(@NotNull BankTransactionRecord transaction) {
        double amount = transaction.getAmount();
        switch (transaction.getOperation()) {
            case WITHDRAW:
                return "-" + CurrencyFormat.format(amount);
            case DEPOSIT:
                return "+" + CurrencyFormat.format(amount);
            case SET:
            default:
                return CurrencyFormat.format(amount);
        }
    }

    private void previousPage() {
        if (paginator.previousPage()) {
            InventoryDrawer.open(this);
        }
    }

    private void nextPage() {
        if (paginator.nextPage()) {
            InventoryDrawer.open(this);
        }
    }
}

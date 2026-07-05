package net.sacredlabyrinth.phaed.simpleclans.commands;

import co.aikar.commands.CommandHelp;
import co.aikar.commands.CommandHelpFormatter;
import co.aikar.commands.CommandIssuer;
import co.aikar.commands.CommandManager;
import co.aikar.commands.CommandParameter;
import co.aikar.commands.HelpEntry;
import net.sacredlabyrinth.phaed.simpleclans.utils.ChatUtils;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;

public class SimpleClansHelpFormatter extends CommandHelpFormatter {

    private static final String ACCENT = "&#d919ff";

    public SimpleClansHelpFormatter(CommandManager manager) {
        super(manager);
    }

    @Override
    public void printHelpHeader(CommandHelp help, CommandIssuer issuer) {
        sendParsed(issuer, lang("command.help.header", getSender(issuer)));
    }

    @Override
    public void printSearchHeader(CommandHelp help, CommandIssuer issuer) {
        printHelpHeader(help, issuer);
    }

    @Override
    public void printDetailedHelpHeader(CommandHelp help, CommandIssuer issuer, HelpEntry entry) {
        printHelpHeader(help, issuer);
    }

    @Override
    public void printHelpCommand(CommandHelp help, CommandIssuer issuer, HelpEntry entry) {
        String description = resolveDescription(entry.getDescription(), key -> lang(key, getSender(issuer)));
        sendParsed(issuer, formatCommandLine(withSlash(entry.getCommand()),
                entry.getParameterSyntax(issuer), description));
    }

    @Override
    public void printSearchEntry(CommandHelp help, CommandIssuer issuer, HelpEntry entry) {
        printHelpCommand(help, issuer, entry);
    }

    @Override
    public void printDetailedHelpCommand(CommandHelp help, CommandIssuer issuer, HelpEntry entry) {
        printHelpCommand(help, issuer, entry);
    }

    @Override
    public void printDetailedParameter(CommandHelp help, CommandIssuer issuer, HelpEntry entry,
                                       CommandParameter parameter) {
        String description = parameter.getDescription();
        if (description == null || description.trim().isEmpty()) {
            return;
        }
        sendParsed(issuer, "&8  &f" + parameter.getDisplayName(issuer) + "&8 - &7" + description);
    }

    @Override
    public void printHelpFooter(CommandHelp help, CommandIssuer issuer) {
        if (help.isOnlyPage()) {
            return;
        }
        sendParsed(issuer, lang("command.help.page", getSender(issuer),
                help.getPage(), help.getTotalPages()));
    }

    @Override
    public void printSearchFooter(CommandHelp help, CommandIssuer issuer) {
        printHelpFooter(help, issuer);
    }

    @Override
    public void printDetailedHelpFooter(CommandHelp help, CommandIssuer issuer, HelpEntry entry) {
        printHelpFooter(help, issuer);
    }

    @NotNull
    static String formatCommandLine(@NotNull String command, @Nullable String parameters,
                                    @Nullable String description) {
        StringBuilder line = new StringBuilder();
        line.append("&7- ").append(ACCENT).append(command.trim());

        if (parameters != null && !parameters.trim().isEmpty()) {
            line.append(' ').append("&f").append(parameters.trim());
        }
        if (description != null && !description.trim().isEmpty()) {
            line.append(' ').append("&8- ").append("&7").append(description.trim());
        }
        return ChatUtils.parseColors(line.toString());
    }

    @NotNull
    static String formatPageFooter(int page, int totalPages) {
        return ChatUtils.parseColors("&8Página &f" + page + "&8/&f" + totalPages);
    }

    @Nullable
    static String resolveDescription(@Nullable String description, @NotNull Function<String, String> translator) {
        if (description == null || description.trim().isEmpty()) {
            return description;
        }
        if (!description.startsWith("{@@") || !description.endsWith("}")) {
            return description;
        }

        String key = description.substring(3, description.length() - 1);
        if (key.trim().isEmpty()) {
            return description;
        }
        String translated = translator.apply(key);
        return translated != null ? translated : description;
    }

    private static void sendParsed(@NotNull CommandIssuer issuer, @Nullable String message) {
        if (message == null) {
            return;
        }
        issuer.sendMessageInternal(ChatUtils.parseColors(message));
    }

    @NotNull
    private static String withSlash(@NotNull String command) {
        String trimmed = command.trim();
        return trimmed.startsWith("/") ? trimmed : "/" + trimmed;
    }

    @Nullable
    private static CommandSender getSender(@Nullable CommandIssuer issuer) {
        if (issuer == null) {
            return null;
        }
        Object rawIssuer = issuer.getIssuer();
        if (rawIssuer instanceof CommandSender) {
            return (CommandSender) rawIssuer;
        }
        return null;
    }
}

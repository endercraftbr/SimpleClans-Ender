package net.sacredlabyrinth.phaed.simpleclans.utils;

import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.sacredlabyrinth.phaed.simpleclans.Clan;
import net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager;
import net.sacredlabyrinth.phaed.simpleclans.ui.InventoryController;
import net.md_5.bungee.api.ChatColor;
import net.md_5.bungee.api.chat.*;
import net.md_5.bungee.api.chat.ComponentBuilder.FormatRetention;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static net.kyori.adventure.text.minimessage.tag.standard.StandardTags.*;
import static net.md_5.bungee.api.ChatColor.COLOR_CHAR;
import static net.md_5.bungee.api.chat.ClickEvent.Action.RUN_COMMAND;
import static net.sacredlabyrinth.phaed.simpleclans.SimpleClans.lang;
import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.*;
import static org.bukkit.ChatColor.GRAY;

public class ChatUtils {

    public static boolean HEX_COLOR_SUPPORT;

    private static final Pattern PLACEHOLDER_PATTERN = Pattern.compile("(%([A-Za-z]+)%)");
    private static final Pattern HEX_COLOR_PATTERN = Pattern.compile("&#([0-9A-Fa-f]{6})");
    private static final Pattern STRIP_COLOR_PATTERN = Pattern.compile("[&§][0-9a-fA-Fk-orK-OR]");
    private static final Pattern HEX_STRIP_COLOR_PATTERN = Pattern.compile("([&§]#[0-9A-Fa-f]{6})|([&§][0-9a-fA-Fk-orK-OR])|([&§]x([&§][a-fA-F0-9]){6})");
    private static final Pattern MINI_MESSAGE_TAG_PATTERN = Pattern.compile("</?[a-z#][^>]*>", Pattern.CASE_INSENSITIVE);
    private static final MiniMessage MINI_MESSAGE = MiniMessage.builder()
            .tags(TagResolver.builder()
                    .resolvers(color(), gradient(), decorations(), reset())
                    .build())
            .build();
    private static final LegacyComponentSerializer LEGACY_SERIALIZER = LegacyComponentSerializer.legacySection();

    static {
        try {
            ChatColor.class.getDeclaredMethod("of", String.class);
            HEX_COLOR_SUPPORT = true;
        } catch (NoSuchMethodException e) {
            HEX_COLOR_SUPPORT = false;
        }
    }

    private ChatUtils() {
    }

    public static String getColorByChar(char character) {
        ChatColor color = ChatColor.getByChar(character);
        return color != null ? color.toString() : Character.toString(character);
    }

    public static String parseColors(@NotNull String text) {
        if (containsMiniMessage(text)) {
            try {
                text = deserializeMiniMessage(text);
            } catch (Exception ignored) {
                // Placeholders like <membro> or already-legacy text are not MiniMessage.
            }
        }
        // Special thanks to the Spigot community!
        // https://www.spigotmc.org/threads/hex-color-code-translate.449748/#post-3867795
        if (HEX_COLOR_SUPPORT) {
            Matcher matcher = HEX_COLOR_PATTERN.matcher(text);
            StringBuffer buffer = new StringBuffer();
            while (matcher.find()) {
                matcher.appendReplacement(buffer, ChatColor.of("#" + matcher.group(1)).toString());
            }
            text = matcher.appendTail(buffer).toString();
        }
        return ChatColor.translateAlternateColorCodes('&', text);
    }

    /**
     * Like {@link #parseColors(String)}, but for player-written text that may hold broken MiniMessage
     * (e.g. {@code <gradient:#000000#FFFFFF>}). Invalid tags are removed instead of being left as raw text.
     */
    public static String parseColorsSafe(@NotNull String text) {
        if (!isValidMiniMessage(text)) {
            text = MINI_MESSAGE_TAG_PATTERN.matcher(text).replaceAll("");
        }
        return parseColors(text);
    }

    public static String stripColors(String text) {
        return stripLegacyColors(parseColors(text));
    }

    public static boolean containsMiniMessage(@NotNull String text) {
        return MINI_MESSAGE_TAG_PATTERN.matcher(text).find();
    }

    public static boolean containsFormatting(@NotNull String text) {
        return text.indexOf('&') >= 0 || text.indexOf('§') >= 0 || containsMiniMessage(text);
    }

    public static boolean isValidMiniMessage(@NotNull String text) {
        if (!containsMiniMessage(text)) {
            return true;
        }
        try {
            // Tags with known names but invalid arguments (e.g. <gradient:#000000#FFFFFF>) are not parsed
            // and survive deserialization as raw text, so check the result instead of the input.
            return !containsMiniMessage(deserializeMiniMessage(text));
        } catch (Exception ignored) {
            return false;
        }
    }

    @NotNull
    public static String deserializeMiniMessage(@NotNull String text) {
        return LEGACY_SERIALIZER.serialize(MINI_MESSAGE.deserialize(text));
    }

    private static String stripLegacyColors(String text) {
        Pattern pattern = HEX_COLOR_SUPPORT ? HEX_STRIP_COLOR_PATTERN : STRIP_COLOR_PATTERN;
        Matcher matcher = pattern.matcher(text);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            matcher.appendReplacement(buffer, "");
        }
        return matcher.appendTail(buffer).toString();
    }

    public static String getLastColorCode(String msg) {
        if (msg.length() < 2) {
            return "";
        }

        String one = msg.substring(msg.length() - 2, msg.length() - 1);
        String two = msg.substring(msg.length() - 1);

        if (one.equals("§")) {
            return one + two;
        }

        if (one.equals("&")) {
            return getColorByChar(two.charAt(0));
        }

        return "";
    }

    public static BaseComponent[] toBaseComponents(@Nullable CommandSender receiver, @NotNull String text) {
        ComponentBuilder builder = new ComponentBuilder("");
        ArrayList<String> placeholders = new ArrayList<>();
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(text);
        while (matcher.find()) {
            placeholders.add(matcher.group(0));
        }
        String[] split = PLACEHOLDER_PATTERN.split(text);
        for (int i = 0; i < split.length; i++) {
            builder.append(split[i]);
            if (i >= placeholders.size()) {
                continue;
            }
            appendPlaceholder(receiver, builder, placeholders.get(i));
        }

        return builder.create();
    }

    @SuppressWarnings("deprecation")
    private static void appendPlaceholder(@Nullable CommandSender receiver, ComponentBuilder builder, String placeholder) {
        Matcher matcher = PLACEHOLDER_PATTERN.matcher(placeholder);
        if (!matcher.find()) {
            return;
        }
        placeholder = matcher.group(2);
        builder.retain(FormatRetention.FORMATTING).append(lang("clickable." + placeholder, receiver))
                .event(new ClickEvent(RUN_COMMAND, resolveClickCommand(placeholder)))
                .event(new HoverEvent(HoverEvent.Action.SHOW_TEXT, TextComponent.fromLegacyText(
                        (lang("hover.click.to." + placeholder, receiver)))));
    }

    @NotNull
    private static String resolveClickCommand(@NotNull String placeholder) {
        if ("accept".equalsIgnoreCase(placeholder)) {
            return "/" + InventoryController.getClanSubcommand(COMMANDS_ACCEPT);
        }
        if ("deny".equalsIgnoreCase(placeholder)) {
            return "/" + InventoryController.getClanSubcommand(COMMANDS_DENY);
        }
        return "/" + placeholder;
    }

    /**
     * Loops through the input and returns the last color codes
     *
     * @param input the input
     * @return the last color codes
     */
    @NotNull
    public static String getLastColors(@NotNull String input) {
        StringBuilder result = new StringBuilder();
        int length = input.length();

        for (int index = length - 1; index > -1; index--) {
            boolean found = false;
            String color = String.valueOf(input.charAt(index));
            if (ChatColor.ALL_CODES.contains(color)) {
                if (index - 1 >= 0) {
                    char section = input.charAt(index - 1);
                    if (section == COLOR_CHAR) {
                        index--;
                        result.insert(0, section + color);
                        found = true;
                    }
                }
            }
            if (!found && result.length() != 0) {
                break;
            }
        }

        return result.toString();
    }

    public static void applyLastColorToFollowingLines(@NotNull List<String> lines) {
        if (lines.get(0).isEmpty() || lines.get(0).charAt(0) != COLOR_CHAR) {
            lines.set(0, ChatColor.WHITE + lines.get(0));
        }
        for (int i = 1; i < lines.size(); i++) {
            final String pLine = lines.get(i - 1);
            final String subLine = lines.get(i);

            if (subLine.isEmpty() || subLine.charAt(0) != COLOR_CHAR) {
                lines.set(i, getLastColors(pLine) + subLine);
            }
        }
    }

    @NotNull
    public static String formatBracketedTag(@NotNull Clan clan, @NotNull SettingsManager settings) {
        String bracketColor = settings.getColored(TAG_BRACKET_COLOR);
        String bracketLeft = settings.getString(TAG_BRACKET_LEFT);
        if (bracketLeft.isEmpty()) {
            bracketLeft = "[";
        }
        String bracketRight = settings.getString(TAG_BRACKET_RIGHT);
        if (bracketRight.isEmpty()) {
            bracketRight = "]";
        }
        return bracketColor + bracketLeft
                + settings.getColored(TAG_DEFAULT_COLOR) + clan.getColorTag()
                + ChatColor.RESET + bracketColor + bracketRight;
    }

    @NotNull
    public static String formatClanLine(@NotNull Clan clan, @NotNull SettingsManager settings) {
        String nameColor = clan.isVerified() ? settings.getColored(PAGE_CLAN_NAME_COLOR) : GRAY.toString();
        return formatBracketedTag(clan, settings) + " " + nameColor + clan.getName();
    }

    /**
     * Checks whether the clan tag is already represented in chat formatting.
     * Used to avoid prepending the tag when Vault/LuckPerms prefixes or format
     * placeholders already inject it (which causes per-character ghosting with gradients).
     */
    public static boolean isClanTagPresentInChat(@NotNull String format, @Nullable String prefix,
                                                 @Nullable String displayName, @NotNull String tagLabel,
                                                 @NotNull String colorTag) {
        if (format.contains("{clan}")) {
            return true;
        }

        String strippedTagLabel = stripColors(tagLabel);
        String strippedColorTag = stripColors(colorTag);
        for (String source : new String[]{format, prefix, displayName}) {
            if (source == null || source.isEmpty()) {
                continue;
            }
            for (String placeholder : CLAN_TAG_CHAT_PLACEHOLDERS) {
                if (source.contains(placeholder)) {
                    return true;
                }
            }
            String strippedSource = stripColors(source);
            if (!strippedTagLabel.isEmpty() && strippedSource.contains(strippedTagLabel)) {
                return true;
            }
            if (!strippedColorTag.isEmpty() && strippedSource.contains(strippedColorTag)) {
                return true;
            }
        }
        return false;
    }

    private static final String[] CLAN_TAG_CHAT_PLACEHOLDERS = {
            "%simpleclans_tag_label%",
            "%simpleclans_clan_color_tag%",
            "{simpleclans_tag_label}",
            "{simpleclans_clan_color_tag}"
    };

}

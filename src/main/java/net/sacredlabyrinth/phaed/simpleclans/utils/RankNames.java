package net.sacredlabyrinth.phaed.simpleclans.utils;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.regex.Pattern;

public final class RankNames {

    private static final Pattern ID_PATTERN = Pattern.compile("^[a-z0-9_]{2,32}$");

    private RankNames() {
    }

    @NotNull
    public static String normalizeId(@Nullable String input) {
        if (input == null) {
            return "";
        }
        return ChatUtils.stripColors(input).trim().toLowerCase()
                .replace(' ', '_')
                .replaceAll("[^a-z0-9_]", "");
    }

    public static boolean isValidId(@NotNull String id) {
        return ID_PATTERN.matcher(id).matches();
    }

    public static boolean matches(@Nullable String stored, @Nullable String query) {
        if (stored == null || query == null) {
            return false;
        }
        if (stored.equals(query)) {
            return true;
        }
        String normalizedStored = normalizeId(stored);
        String normalizedQuery = normalizeId(query);
        if (!normalizedStored.isEmpty() && normalizedStored.equals(normalizedQuery)) {
            return true;
        }
        return stored.equalsIgnoreCase(query);
    }
}

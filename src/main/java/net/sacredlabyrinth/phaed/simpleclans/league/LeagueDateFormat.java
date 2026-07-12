package net.sacredlabyrinth.phaed.simpleclans.league;

import net.sacredlabyrinth.phaed.simpleclans.SimpleClans;
import org.jetbrains.annotations.Nullable;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

import static net.sacredlabyrinth.phaed.simpleclans.managers.SettingsManager.ConfigField.DATE_TIME_PATTERN;

public final class LeagueDateFormat {

    private LeagueDateFormat() {
    }

    public static String formatDisplay(@Nullable LocalDateTime value) {
        if (value == null) {
            return "";
        }
        String pattern = "HH:mm - dd/MM/yyyy";
        SimpleClans plugin = SimpleClans.getInstance();
        if (plugin != null && plugin.getSettingsManager() != null) {
            pattern = plugin.getSettingsManager().getString(DATE_TIME_PATTERN);
        }
        try {
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern(pattern);
            return value.atZone(ZoneId.systemDefault()).format(formatter);
        } catch (IllegalArgumentException | DateTimeParseException ex) {
            return DateTimeFormatter.ofPattern("HH:mm - dd/MM/yyyy")
                    .format(value.atZone(ZoneId.systemDefault()));
        }
    }
}

package net.sacredlabyrinth.phaed.simpleclans.league;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

public final class LeagueDateFormat {

    public static final String PATTERN = "dd/MM/yyyy-HH:mm";
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern(PATTERN);

    private LeagueDateFormat() {
    }

    public static LocalDateTime parse(String value) {
        return LocalDateTime.parse(value, FORMATTER);
    }

    public static String format(LocalDateTime value) {
        return FORMATTER.format(value);
    }

    public static boolean isValid(String value) {
        try {
            parse(value);
            return true;
        } catch (DateTimeParseException ex) {
            return false;
        }
    }
}

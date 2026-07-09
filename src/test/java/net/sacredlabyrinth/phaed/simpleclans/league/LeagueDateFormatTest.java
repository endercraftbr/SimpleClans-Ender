package net.sacredlabyrinth.phaed.simpleclans.league;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LeagueDateFormatTest {

    @Test
    void parsesCommandDateTime() {
        LocalDateTime parsed = LeagueDateFormat.parse("03/07/2026-19:10");

        assertEquals(LocalDateTime.of(2026, 7, 3, 19, 10), parsed);
    }

    @Test
    void formatsCommandDateTime() {
        String formatted = LeagueDateFormat.format(LocalDateTime.of(2026, 7, 3, 19, 10));

        assertEquals("03/07/2026-19:10", formatted);
    }

    @Test
    void formatsDisplayDateTime() {
        String formatted = LeagueDateFormat.formatDisplay(LocalDateTime.of(2026, 7, 3, 23, 48));

        assertEquals("03/07/2026 23:48", formatted);
    }

    @Test
    void formatsDisplayNullAsDash() {
        assertEquals("-", LeagueDateFormat.formatDisplay(null));
    }

    @Test
    void rejectsIsoFormat() {
        assertThrows(DateTimeParseException.class, () -> LeagueDateFormat.parse("2026-07-03T19:10"));
    }

    @Test
    void validatesFormat() {
        assertTrue(LeagueDateFormat.isValid("03/07/2026-19:10"));
        assertFalse(LeagueDateFormat.isValid("2026-07-03T19:10"));
    }
}

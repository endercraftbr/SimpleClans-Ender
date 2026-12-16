package net.sacredlabyrinth.phaed.simpleclans.ui.frames;

import net.sacredlabyrinth.phaed.simpleclans.league.api.LeagueClanRef;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class ActiveClanSelectionFrameTest {

    private Player viewer;
    private LeagueClanRef survival;
    private LeagueClanRef oneblock;

    @BeforeEach
    void setUp() {
        viewer = mock(Player.class);
        survival = new LeagueClanRef("survival", 10L, "ALPHA", "Survival Alpha");
        oneblock = new LeagueClanRef("oneblock", 20L, "ALPHA", "OneBlock Alpha");
    }

    @Test
    void closeWithoutChoiceCancelsGeneration() {
        AtomicLong cancelled = new AtomicLong(-1L);
        ActiveClanSelectionFrame frame = frame(7L, cancelled, new AtomicReference<>());

        frame.onClose();

        assertEquals(7L, cancelled.get());
        assertFalse(frame.isSelectionSubmitted());
    }

    @Test
    void clickMarksSelectionBeforeCloseAndDoesNotCancel() {
        AtomicLong cancelled = new AtomicLong(-1L);
        AtomicReference<LeagueClanRef> selected = new AtomicReference<>();
        ActiveClanSelectionFrame frame = frame(3L, cancelled, selected);

        frame.submitSelection(survival);
        frame.onClose();

        assertTrue(frame.isSelectionSubmitted());
        assertEquals(survival, selected.get());
        assertEquals(-1L, cancelled.get());
    }

    @Test
    void staleMenuClickIgnoredAfterSubmission() {
        AtomicReference<LeagueClanRef> selected = new AtomicReference<>();
        AtomicLong cancelled = new AtomicLong(-1L);
        ActiveClanSelectionFrame frame = frame(1L, cancelled, selected);

        frame.submitSelection(survival);
        frame.submitSelection(oneblock);

        assertEquals(survival, selected.get());
    }

    @Test
    void frameExposesGenerationAndSizedInventoryWithoutSelecting() {
        AtomicBoolean selectCalled = new AtomicBoolean(false);
        ActiveClanSelectionFrame frame = new ActiveClanSelectionFrame(
                viewer,
                2L,
                Arrays.asList(survival, oneblock),
                groupId -> "survival".equals(groupId) ? "Survival" : "OneBlock",
                (generation, ref) -> selectCalled.set(true),
                generation -> {
                },
                "Select");

        assertEquals(2L, frame.getGeneration());
        assertEquals(9, frame.getSize());
        assertTrue(frame.getComponents().isEmpty());
        assertFalse(selectCalled.get());
    }

    @Test
    void emptyMembershipsYieldsMinimumInventorySize() {
        ActiveClanSelectionFrame frame = new ActiveClanSelectionFrame(
                viewer,
                1L,
                Collections.emptyList(),
                groupId -> groupId,
                (generation, ref) -> {
                },
                generation -> {
                },
                "Select");
        assertEquals(9, frame.getSize());
        assertTrue(frame.getComponents().isEmpty());
    }

    private ActiveClanSelectionFrame frame(long generation,
                                           AtomicLong cancelled,
                                           AtomicReference<LeagueClanRef> selected) {
        return new ActiveClanSelectionFrame(
                viewer,
                generation,
                Arrays.asList(survival, oneblock),
                groupId -> groupId,
                (gen, ref) -> selected.set(ref),
                cancelled::set,
                "Select");
    }
}

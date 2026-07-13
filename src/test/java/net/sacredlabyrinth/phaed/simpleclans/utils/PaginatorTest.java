package net.sacredlabyrinth.phaed.simpleclans.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class PaginatorTest {

    @Test
    void clampCurrentPageMovesBackWhenPageBecomesEmpty() {
        Paginator paginator = new Paginator(21, 22);
        paginator.nextPage();
        assertEquals(1, paginator.getCurrentPage());

        paginator.setTotalElements(21);
        paginator.clampCurrentPage();

        assertEquals(0, paginator.getCurrentPage());
    }

    @Test
    void clampCurrentPageResetsToZeroWhenNoElements() {
        Paginator paginator = new Paginator(21, 5);
        paginator.setTotalElements(0);
        paginator.clampCurrentPage();

        assertEquals(0, paginator.getCurrentPage());
        assertFalse(paginator.hasNextPage());
        assertFalse(paginator.hasPreviousPage());
    }

    @Test
    void setTotalElementsUpdatesTotalCount() {
        Paginator paginator = new Paginator(21, 10);
        paginator.setTotalElements(42);

        assertEquals(42, paginator.getTotalElements());
    }
}

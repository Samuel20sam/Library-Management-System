package com.airtribe.library.model;

import com.airtribe.library.exception.InvalidOperationException;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookCopyTest {

    private final BookCopy copy = new BookCopy("C-0001", "9780441172719", "BR-01", LocalDate.of(2026, 12, 1));

    @Test
    void borrowAndReturnAtAnotherBranchMovesTheCopy() {
        copy.markBorrowed();
        assertEquals(CopyStatus.BORROWED, copy.getStatus());
        copy.markReturned("BR-02");
        assertTrue(copy.isAvailable());
        assertEquals("BR-02", copy.getBranchId());
    }

    @Test
    void holdIsForOnePatronAndCanBeReleased() {
        copy.placeOnHold("P-001");
        assertTrue(copy.isHeldFor("P-001"));
        assertEquals(false, copy.isHeldFor("P-002"));
        copy.releaseHold();
        assertTrue(copy.isAvailable());
        assertNull(copy.getHeldForPatronId());
    }

    @Test
    void heldCopyCanBeBorrowedAndForgetsTheHold() {
        copy.placeOnHold("P-001");
        copy.markBorrowed();
        assertEquals(CopyStatus.BORROWED, copy.getStatus());
        assertNull(copy.getHeldForPatronId());
    }

    @Test
    void transitMovesTheCopyOnlyWhenReceived() {
        copy.sendInTransit();
        assertEquals("BR-01", copy.getBranchId());
        copy.receiveAt("BR-02");
        assertEquals("BR-02", copy.getBranchId());
        assertTrue(copy.isAvailable());
    }

    @Test
    void illegalTransitionsAreRefusedWithTheCurrentStatus() {
        copy.markBorrowed();
        InvalidOperationException e = assertThrows(InvalidOperationException.class, copy::sendInTransit);
        assertEquals("Copy C-0001 is borrowed, so it cannot be sent to another branch", e.getMessage());
        assertThrows(InvalidOperationException.class, copy::markBorrowed);
        assertThrows(InvalidOperationException.class, () -> copy.placeOnHold("P-001"));
        assertThrows(InvalidOperationException.class, copy::releaseHold);
        assertThrows(InvalidOperationException.class, () -> copy.receiveAt("BR-02"));
    }

    @Test
    void returningAnAvailableCopyIsRefused() {
        assertThrows(InvalidOperationException.class, () -> copy.markReturned("BR-01"));
    }
}

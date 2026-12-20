package com.airtribe.library.service;

import com.airtribe.library.TestLibrary;
import com.airtribe.library.event.LibraryEventType;
import com.airtribe.library.exception.DuplicateException;
import com.airtribe.library.exception.InvalidOperationException;
import com.airtribe.library.exception.NotAvailableException;
import com.airtribe.library.exception.ValidationException;
import com.airtribe.library.model.BookCopy;
import com.airtribe.library.model.CopyStatus;
import com.airtribe.library.model.Genre;
import com.airtribe.library.model.Loan;
import com.airtribe.library.model.Patron;
import com.airtribe.library.model.Reservation;
import com.airtribe.library.model.ReservationStatus;
import com.airtribe.library.model.Transfer;
import com.airtribe.library.model.TransferStatus;
import com.airtribe.library.service.InventoryService.Summary;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.airtribe.library.TestLibrary.DUNE;
import static com.airtribe.library.TestLibrary.FOUNDATION;
import static com.airtribe.library.TestLibrary.HOBBIT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BranchAndInventoryTest {

    private final TestLibrary t = new TestLibrary();
    private final BranchService branches = t.lib.branches();
    private final InventoryService inventory = t.lib.inventory();

    @Test
    void branchNamesAreUniqueAndRequired() {
        assertThrows(DuplicateException.class, () -> branches.addBranch("central library", "Elsewhere"));
        assertThrows(ValidationException.class, () -> branches.addBranch(" ", ""));
        assertEquals("BR-03", branches.addBranch("Hillview Branch", "27 Hill Road").getId());
    }

    @Test
    void transferIsTwoStepsAndTheCopyCannotBeLentInTransit() {
        t.book(FOUNDATION, "Foundation", "Isaac Asimov", Genre.SCIENCE_FICTION, t.riverside, 1);
        BookCopy copy = t.lib.catalog().copiesOf(FOUNDATION).get(0);
        Patron meera = t.standard("Meera Iyer");

        Transfer transfer = branches.transferCopy(copy.getId(), t.central.getId());
        assertEquals(CopyStatus.IN_TRANSIT, copy.getStatus());
        assertEquals(List.of(transfer), branches.inTransit());
        assertThrows(NotAvailableException.class, () -> t.lib.lending().checkout(meera.getId(), FOUNDATION, t.central.getId()));

        branches.receiveTransfer(transfer.getId());
        assertEquals(TransferStatus.RECEIVED, transfer.getStatus());
        assertEquals(t.central.getId(), copy.getBranchId());
        assertTrue(copy.isAvailable());
        t.lib.lending().checkout(meera.getId(), FOUNDATION, t.central.getId());
        assertThrows(InvalidOperationException.class, () -> branches.receiveTransfer(transfer.getId()));
        assertEquals(1, t.count(LibraryEventType.TRANSFER_STARTED));
        assertEquals(1, t.count(LibraryEventType.TRANSFER_RECEIVED));
    }

    @Test
    void onlyAnAvailableCopyCanTravelAndNotToItsOwnBranch() {
        t.dune(1);
        BookCopy copy = t.lib.catalog().copiesOf(DUNE).get(0);
        assertThrows(InvalidOperationException.class, () -> branches.transferCopy(copy.getId(), t.central.getId()));
        t.lib.lending().checkout(t.student("Asha Rao").getId(), DUNE, t.central.getId());
        InvalidOperationException e = assertThrows(InvalidOperationException.class,
                () -> branches.transferCopy(copy.getId(), t.riverside.getId()));
        assertEquals("Copy C-0001 is borrowed, so it cannot be sent to another branch", e.getMessage());
    }

    @Test
    void aReceivedCopyGoesToTheReservationQueueAtItsNewBranch() {
        t.dune(1);
        t.lib.catalog().addCopies(DUNE, t.riverside.getId(), 1);
        Patron asha = t.student("Asha Rao");
        Patron meera = t.standard("Meera Iyer");
        t.lib.lending().checkout(asha.getId(), DUNE, t.central.getId());
        Reservation reservation = t.lib.reservations().reserve(meera.getId(), DUNE, t.central.getId());

        BookCopy riversideCopy = t.lib.catalog().copiesOf(DUNE).get(1);
        Transfer transfer = branches.transferCopy(riversideCopy.getId(), t.central.getId());
        branches.receiveTransfer(transfer.getId());

        assertEquals(ReservationStatus.READY, reservation.getStatus());
        assertTrue(riversideCopy.isHeldFor(meera.getId()));
    }

    @Test
    void inventoryCountsEveryStatusPerBranchAndInTotal() {
        t.dune(3);
        t.book(HOBBIT, "The Hobbit", "J.R.R. Tolkien", Genre.FANTASY, t.riverside, 1);
        Patron asha = t.student("Asha Rao");
        Patron meera = t.standard("Meera Iyer");
        Loan loan = t.lib.lending().checkout(asha.getId(), DUNE, t.central.getId());   // C-0001 borrowed
        BookCopy second = t.lib.catalog().copiesOf(DUNE).get(1);
        branches.transferCopy(second.getId(), t.riverside.getId());                     // C-0002 in transit
        t.lib.lending().checkout(meera.getId(), DUNE, t.central.getId());              // C-0003 borrowed
        t.lib.reservations().reserve(t.student("Karan Singh").getId(), DUNE, t.central.getId());
        t.lib.lending().returnBook(loan.getCopyId(), t.central.getId());              // C-0001 on hold

        Summary central = inventory.summary(t.central.getId());
        assertEquals(new InventoryService.Counts(3, 0, 1, 1, 1), central.copies());
        assertEquals(1, central.titles());
        Summary all = inventory.summary();
        assertEquals(new InventoryService.Counts(4, 1, 1, 1, 1), all.copies());
        assertEquals(2, all.titles());
        assertEquals(3, inventory.summaryByBranch().size(), "two branches and the total");

        assertEquals(List.of("The Hobbit"), inventory.availableBooks(null).stream().map(a -> a.book().getTitle()).toList());
        assertEquals(List.of("Dune"), inventory.borrowedBooks().stream().map(a -> a.book().getTitle()).toList());
        assertEquals(0L, inventory.availableCopiesByBranch(DUNE).get(t.central));
    }
}

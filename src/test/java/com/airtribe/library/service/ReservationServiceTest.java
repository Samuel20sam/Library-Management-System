package com.airtribe.library.service;

import com.airtribe.library.TestLibrary;
import com.airtribe.library.event.LibraryEventType;
import com.airtribe.library.exception.DuplicateException;
import com.airtribe.library.exception.InvalidOperationException;
import com.airtribe.library.exception.NotAvailableException;
import com.airtribe.library.model.BookCopy;
import com.airtribe.library.model.CopyStatus;
import com.airtribe.library.model.Genre;
import com.airtribe.library.model.Loan;
import com.airtribe.library.model.Notification;
import com.airtribe.library.model.Patron;
import com.airtribe.library.model.Reservation;
import com.airtribe.library.model.ReservationStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.airtribe.library.TestLibrary.DUNE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReservationServiceTest {

    private final TestLibrary t = new TestLibrary();
    private final ReservationService reservations = t.lib.reservations();
    private final LendingService lending = t.lib.lending();
    private Patron asha;
    private Patron meera;
    private Patron karan;
    private Loan ashaLoan;

    @BeforeEach
    void oneCopyOut() {
        t.dune(1);
        asha = t.student("Asha Rao");
        meera = t.standard("Meera Iyer");
        karan = t.student("Karan Singh");
        ashaLoan = lending.checkout(asha.getId(), DUNE, t.central.getId());
    }

    @Test
    void queueIsFirstComeFirstServed() {
        Reservation first = reservations.reserve(meera.getId(), DUNE, t.central.getId());
        Reservation second = reservations.reserve(karan.getId(), DUNE, t.central.getId());
        assertEquals(1, reservations.queuePosition(first));
        assertEquals(2, reservations.queuePosition(second));
        assertEquals(List.of(first, second), reservations.queueFor(DUNE));
    }

    @Test
    void returnHoldsTheCopyForTheFirstPatronAndNotifiesThem() {
        reservations.reserve(meera.getId(), DUNE, t.central.getId());
        reservations.reserve(karan.getId(), DUNE, t.central.getId());

        ReturnReceipt receipt = lending.returnBook(ashaLoan.getCopyId(), t.central.getId());

        Reservation ready = receipt.heldFor();
        assertEquals(meera.getId(), ready.getPatronId());
        assertEquals(ReservationStatus.READY, ready.getStatus());
        assertEquals(t.today().plusDays(ReservationService.DEFAULT_HOLD_DAYS), ready.getHoldExpiresOn());
        BookCopy copy = t.lib.catalog().copiesOf(DUNE).get(0);
        assertTrue(copy.isHeldFor(meera.getId()));
        List<Notification> inbox = t.lib.notifications().inbox(meera.getId());
        assertEquals(1, inbox.size());
        assertEquals("Your reserved book is ready", inbox.get(0).getSubject());
        assertTrue(inbox.get(0).getMessage().startsWith("Hi Meera, 'Dune' is ready for you at Central Library"));
        assertTrue(t.lib.notifications().inbox(karan.getId()).isEmpty());
    }

    @Test
    void aHeldCopyCanOnlyBeBorrowedByThePatronItIsHeldFor() {
        Reservation reservation = reservations.reserve(meera.getId(), DUNE, t.central.getId());
        lending.returnBook(ashaLoan.getCopyId(), t.central.getId());

        NotAvailableException e = assertThrows(NotAvailableException.class,
                () -> lending.checkout(karan.getId(), DUNE, t.central.getId()));
        assertTrue(e.getMessage().contains("held for other patrons' reservations"));

        lending.checkout(meera.getId(), DUNE, t.central.getId());
        assertEquals(ReservationStatus.FULFILLED, reservation.getStatus());
        assertEquals(1, t.count(LibraryEventType.RESERVATION_FULFILLED));
    }

    @Test
    void anUncollectedHoldExpiresAndPassesToTheNextPatron() {
        Reservation first = reservations.reserve(meera.getId(), DUNE, t.central.getId());
        Reservation second = reservations.reserve(karan.getId(), DUNE, t.central.getId());
        lending.returnBook(ashaLoan.getCopyId(), t.central.getId());

        t.advance(3);
        assertEquals(ReservationStatus.READY, first.getStatus(), "the last pickup day is still allowed");
        t.advance(1);

        assertEquals(ReservationStatus.EXPIRED, first.getStatus());
        assertEquals(ReservationStatus.READY, second.getStatus());
        assertTrue(t.lib.catalog().copiesOf(DUNE).get(0).isHeldFor(karan.getId()));
        assertEquals("Your hold has expired", t.lib.notifications().inbox(meera.getId()).get(0).getSubject());
    }

    @Test
    void cancellingAReadyReservationPassesTheCopyOn() {
        Reservation first = reservations.reserve(meera.getId(), DUNE, t.central.getId());
        Reservation second = reservations.reserve(karan.getId(), DUNE, t.central.getId());
        lending.returnBook(ashaLoan.getCopyId(), t.central.getId());

        reservations.cancel(first.getId());

        assertEquals(ReservationStatus.CANCELLED, first.getStatus());
        assertEquals(ReservationStatus.READY, second.getStatus());
        assertThrows(InvalidOperationException.class, () -> reservations.cancel(first.getId()));
    }

    @Test
    void cancellingTheLastReservationPutsTheCopyBackOnTheShelf() {
        Reservation only = reservations.reserve(meera.getId(), DUNE, t.central.getId());
        lending.returnBook(ashaLoan.getCopyId(), t.central.getId());
        reservations.cancel(only.getId());
        assertEquals(CopyStatus.AVAILABLE, t.lib.catalog().copiesOf(DUNE).get(0).getStatus());
    }

    @Test
    void reservingIsRefusedWhenACopyIsOnTheShelfAtThatBranch() {
        t.lib.catalog().addCopies(DUNE, t.central.getId(), 1);
        InvalidOperationException e = assertThrows(InvalidOperationException.class,
                () -> reservations.reserve(meera.getId(), DUNE, t.central.getId()));
        assertTrue(e.getMessage().contains("check it out instead"));
    }

    @Test
    void reservingTwiceOrReservingABookYouHaveIsRefused() {
        reservations.reserve(meera.getId(), DUNE, t.central.getId());
        assertThrows(DuplicateException.class, () -> reservations.reserve(meera.getId(), DUNE, t.central.getId()));
        assertThrows(InvalidOperationException.class, () -> reservations.reserve(asha.getId(), DUNE, t.central.getId()));
    }

    @Test
    void reservingABookWithNoCopiesIsRefused() {
        t.book(TestLibrary.MARTIAN, "The Martian", "Andy Weir", Genre.SCIENCE_FICTION, t.central, 0);
        assertThrows(InvalidOperationException.class,
                () -> reservations.reserve(meera.getId(), TestLibrary.MARTIAN, t.central.getId()));
    }

    @Test
    void aCopyReturnedAtAnotherBranchIsNotHeldForThisBranchsQueue() {
        reservations.reserve(meera.getId(), DUNE, t.central.getId());
        ReturnReceipt receipt = lending.returnBook(ashaLoan.getCopyId(), t.riverside.getId());
        assertTrue(receipt.hold().isEmpty());
        assertTrue(reservations.hasWaitingReservations(DUNE));
    }

    @Test
    void borrowingAnotherCopyFulfilsTheReservationAndFreesTheHeldCopy() {
        Reservation meeraReservation = reservations.reserve(meera.getId(), DUNE, t.central.getId());
        Reservation karanReservation = reservations.reserve(karan.getId(), DUNE, t.central.getId());
        lending.returnBook(ashaLoan.getCopyId(), t.central.getId()); // C-0001 held for Meera
        t.lib.catalog().addCopies(DUNE, t.riverside.getId(), 1);    // C-0002 at Riverside

        lending.checkout(meera.getId(), DUNE, t.riverside.getId());

        assertEquals(ReservationStatus.FULFILLED, meeraReservation.getStatus());
        assertEquals(ReservationStatus.READY, karanReservation.getStatus(), "the freed copy goes to the next patron");
        assertTrue(t.lib.catalog().copiesOf(DUNE).get(0).isHeldFor(karan.getId()));
    }

    @Test
    void reservationsOfAPatronIncludeClosedOnes() {
        Reservation r = reservations.reserve(meera.getId(), DUNE, t.central.getId());
        reservations.cancel(r.getId());
        assertEquals(List.of(r), reservations.reservationsOf(meera.getId()));
        assertTrue(reservations.activeReservations().isEmpty());
    }
}

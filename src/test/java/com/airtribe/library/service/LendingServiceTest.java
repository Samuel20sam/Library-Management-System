package com.airtribe.library.service;

import com.airtribe.library.TestLibrary;
import com.airtribe.library.event.LibraryEventType;
import com.airtribe.library.exception.InvalidOperationException;
import com.airtribe.library.exception.LimitExceededException;
import com.airtribe.library.exception.NotAvailableException;
import com.airtribe.library.exception.NotFoundException;
import com.airtribe.library.model.BookCopy;
import com.airtribe.library.model.CopyStatus;
import com.airtribe.library.model.Genre;
import com.airtribe.library.model.Loan;
import com.airtribe.library.model.LoanStatus;
import com.airtribe.library.model.Patron;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static com.airtribe.library.TestLibrary.CLEAN_CODE;
import static com.airtribe.library.TestLibrary.DUNE;
import static com.airtribe.library.TestLibrary.FOUNDATION;
import static com.airtribe.library.TestLibrary.HOBBIT;
import static com.airtribe.library.TestLibrary.ORIENT_EXPRESS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LendingServiceTest {

    private final TestLibrary t = new TestLibrary();
    private final LendingService lending = t.lib.lending();

    @Test
    void checkoutUsesThePatronsLoanPeriod() {
        t.dune(3);
        Loan student = lending.checkout(t.student("Asha Rao").getId(), DUNE, t.central.getId());
        Loan faculty = lending.checkout(t.faculty("Rahul Mehta").getId(), DUNE, t.central.getId());
        Loan standard = lending.checkout(t.standard("Meera Iyer").getId(), "0-441-17271-7", t.central.getId());
        assertEquals(t.today().plusDays(14), student.getDueDate());
        assertEquals(t.today().plusDays(30), faculty.getDueDate());
        assertEquals(t.today().plusDays(21), standard.getDueDate());
        assertEquals(CopyStatus.BORROWED, t.lib.catalog().copiesOf(DUNE).get(0).getStatus());
        assertEquals(3, t.count(LibraryEventType.BOOK_CHECKED_OUT));
    }

    @Test
    void studentLimitIsThreeBooks() {
        addFourBooks();
        Patron asha = t.student("Asha Rao");
        lending.checkout(asha.getId(), DUNE, t.central.getId());
        lending.checkout(asha.getId(), HOBBIT, t.central.getId());
        lending.checkout(asha.getId(), CLEAN_CODE, t.central.getId());
        LimitExceededException e = assertThrows(LimitExceededException.class,
                () -> lending.checkout(asha.getId(), ORIENT_EXPRESS, t.central.getId()));
        assertEquals("Asha Rao already has 3 of the 3 books allowed for Student members", e.getMessage());
    }

    @Test
    void aPatronCannotBorrowTwoCopiesOfTheSameBook() {
        t.dune(2);
        Patron asha = t.student("Asha Rao");
        lending.checkout(asha.getId(), DUNE, t.central.getId());
        assertThrows(InvalidOperationException.class, () -> lending.checkout(asha.getId(), DUNE, t.central.getId()));
    }

    @Test
    void notAvailableSaysWhereCopiesAre() {
        t.book(FOUNDATION, "Foundation", "Isaac Asimov", Genre.SCIENCE_FICTION, t.riverside, 1);
        NotAvailableException e = assertThrows(NotAvailableException.class,
                () -> lending.checkout(t.student("Asha Rao").getId(), FOUNDATION, t.central.getId()));
        assertTrue(e.getMessage().contains("Available at: Riverside Branch (1)"), e.getMessage());
    }

    @Test
    void notAvailableSuggestsAReservationWhenEveryCopyIsOut() {
        t.dune(1);
        lending.checkout(t.student("Asha Rao").getId(), DUNE, t.central.getId());
        NotAvailableException e = assertThrows(NotAvailableException.class,
                () -> lending.checkout(t.student("Karan Singh").getId(), DUNE, t.central.getId()));
        assertTrue(e.getMessage().contains("reserve it"), e.getMessage());
    }

    @Test
    void overdueBooksBlockNewCheckouts() {
        t.dune(1);
        t.book(HOBBIT, "The Hobbit", "J.R.R. Tolkien", Genre.FANTASY, t.central, 1);
        Patron asha = t.student("Asha Rao");
        lending.checkout(asha.getId(), DUNE, t.central.getId());
        t.advance(15);
        InvalidOperationException e = assertThrows(InvalidOperationException.class,
                () -> lending.checkout(asha.getId(), HOBBIT, t.central.getId()));
        assertTrue(e.getMessage().contains("1 overdue book ('Dune')"), e.getMessage());
    }

    @Test
    void lateReturnIsChargedByThePatronsRule() {
        t.dune(2);
        Patron asha = t.student("Asha Rao");
        Patron rahul = t.faculty("Rahul Mehta");
        Loan student = lending.checkout(asha.getId(), DUNE, t.central.getId());
        Loan faculty = lending.checkout(rahul.getId(), DUNE, t.central.getId());
        t.advance(40); // student: 26 days late; faculty: 10 days late

        ReturnReceipt studentReturn = lending.returnBook(student.getCopyId(), t.central.getId());
        ReturnReceipt facultyReturn = lending.returnBook(faculty.getCopyId(), t.central.getId());

        assertEquals(26, studentReturn.daysLate());
        assertEquals(new BigDecimal("50.00"), studentReturn.lateFee(), "26 x 2.00 = 52.00, capped at 50.00");
        assertEquals(10, facultyReturn.daysLate());
        assertEquals(new BigDecimal("0.00"), facultyReturn.lateFee());
        assertEquals(LoanStatus.RETURNED, student.statusOn(t.today()));
        assertTrue(student.wasReturnedLate());
    }

    @Test
    void onTimeReturnIsFree() {
        t.dune(1);
        Loan loan = lending.checkout(t.standard("Meera Iyer").getId(), DUNE, t.central.getId());
        t.advance(21);
        ReturnReceipt receipt = lending.returnBook(loan.getCopyId(), t.central.getId());
        assertFalse(receipt.wasLate());
        assertEquals(new BigDecimal("0.00"), receipt.lateFee());
        assertNull(receipt.heldFor());
    }

    @Test
    void returnAtAnotherBranchMovesTheCopyThere() {
        t.dune(1);
        Loan loan = lending.checkout(t.student("Asha Rao").getId(), DUNE, t.central.getId());
        lending.returnBook(loan.getCopyId(), t.riverside.getId());
        BookCopy copy = t.lib.catalog().copiesOf(DUNE).get(0);
        assertEquals(t.riverside.getId(), copy.getBranchId());
        assertTrue(copy.isAvailable());
        assertEquals(t.riverside.getId(), loan.getReturnBranchId());
    }

    @Test
    void returningACopyThatIsNotOnLoanIsRefused() {
        t.dune(1);
        assertThrows(InvalidOperationException.class, () -> lending.returnBook("C-0001", t.central.getId()));
        assertThrows(NotFoundException.class, () -> lending.returnBook("C-9999", t.central.getId()));
    }

    @Test
    void renewAddsOneLoanPeriodUpToTheLimit() {
        t.dune(1);
        Loan loan = lending.checkout(t.student("Asha Rao").getId(), DUNE, t.central.getId());
        lending.renew(loan.getId());
        lending.renew(loan.getId());
        assertEquals(t.today().plusDays(42), loan.getDueDate());
        assertEquals(2, loan.getRenewals());
        assertThrows(LimitExceededException.class, () -> lending.renew(loan.getId()));
    }

    @Test
    void renewIsRefusedWhenOverdueOrWhenSomeoneIsWaiting() {
        t.dune(1);
        t.book(HOBBIT, "The Hobbit", "J.R.R. Tolkien", Genre.FANTASY, t.central, 1);
        Patron asha = t.student("Asha Rao");
        Loan dune = lending.checkout(asha.getId(), DUNE, t.central.getId());
        Loan hobbit = lending.checkout(asha.getId(), HOBBIT, t.central.getId());
        t.lib.reservations().reserve(t.standard("Meera Iyer").getId(), DUNE, t.central.getId());
        assertThrows(InvalidOperationException.class, () -> lending.renew(dune.getId()));

        t.advance(15);
        InvalidOperationException e = assertThrows(InvalidOperationException.class, () -> lending.renew(hobbit.getId()));
        assertTrue(e.getMessage().contains("is overdue"));
    }

    @Test
    void renewingAReturnedLoanIsRefused() {
        t.dune(1);
        Loan loan = lending.checkout(t.student("Asha Rao").getId(), DUNE, t.central.getId());
        lending.returnBook(loan.getCopyId(), t.central.getId());
        assertThrows(InvalidOperationException.class, () -> lending.renew(loan.getId()));
    }

    @Test
    void overdueNoticeIsSentOnceAndListsTheLoan() {
        t.dune(1);
        Patron asha = t.student("Asha Rao");
        lending.checkout(asha.getId(), DUNE, t.central.getId());
        t.advance(15);
        t.advance(3);
        assertEquals(1, t.count(LibraryEventType.LOAN_OVERDUE));
        assertEquals(1, lending.overdueLoans().size());
        assertEquals("Overdue book", t.lib.notifications().inbox(asha.getId()).get(0).getSubject());
    }

    @Test
    void activeLoansAreSortedByDueDate() {
        t.dune(2);
        Loan standard = lending.checkout(t.standard("Meera Iyer").getId(), DUNE, t.central.getId());
        Loan student = lending.checkout(t.student("Asha Rao").getId(), DUNE, t.central.getId());
        assertEquals(java.util.List.of(student, standard), lending.activeLoans());
    }

    private void addFourBooks() {
        t.dune(1);
        t.book(HOBBIT, "The Hobbit", "J.R.R. Tolkien", Genre.FANTASY, t.central, 1);
        t.book(CLEAN_CODE, "Clean Code", "Robert C. Martin", Genre.TECHNOLOGY, t.central, 1);
        t.book(ORIENT_EXPRESS, "Murder on the Orient Express", "Agatha Christie", Genre.MYSTERY, t.central, 1);
    }
}

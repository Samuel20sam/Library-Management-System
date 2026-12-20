package com.airtribe.library.service;

import com.airtribe.library.TestLibrary;
import com.airtribe.library.event.LibraryEventType;
import com.airtribe.library.exception.DuplicateException;
import com.airtribe.library.exception.FieldError;
import com.airtribe.library.exception.LimitExceededException;
import com.airtribe.library.exception.NotFoundException;
import com.airtribe.library.exception.ValidationException;
import com.airtribe.library.model.FacultyPatron;
import com.airtribe.library.model.Genre;
import com.airtribe.library.model.Loan;
import com.airtribe.library.model.MembershipType;
import com.airtribe.library.model.Patron;
import com.airtribe.library.model.StudentPatron;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static com.airtribe.library.TestLibrary.CLEAN_CODE;
import static com.airtribe.library.TestLibrary.DUNE;
import static com.airtribe.library.TestLibrary.HOBBIT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PatronServiceTest {

    private final TestLibrary t = new TestLibrary();
    private final PatronService patrons = t.lib.patrons();

    @Test
    void registerGivesSequentialIdsAndTheRightSubclass() {
        Patron asha = patrons.register(MembershipType.STUDENT, "Asha Rao", "asha@example.com", "+91 98450 11111",
                EnumSet.of(Genre.FANTASY));
        Patron rahul = patrons.register(MembershipType.FACULTY, "Rahul Mehta", "rahul@example.com", null, Set.of());
        assertEquals("P-001", asha.getId());
        assertEquals("P-002", rahul.getId());
        assertInstanceOf(StudentPatron.class, asha);
        assertInstanceOf(FacultyPatron.class, rahul);
        assertEquals(t.today(), asha.getMemberSince());
        assertEquals(2, t.count(LibraryEventType.PATRON_REGISTERED));
    }

    @Test
    void emailMustBeUniqueIgnoringCase() {
        t.student("Asha Rao");
        assertThrows(DuplicateException.class, () ->
                patrons.register(MembershipType.STANDARD, "Other", "ASHA.RAO@example.com", null, Set.of()));
    }

    @Test
    void registerReportsEveryInvalidField() {
        ValidationException e = assertThrows(ValidationException.class, () ->
                patrons.register(null, "", "bad", "12", Set.of()));
        assertEquals(List.of("membershipType", "name", "email", "phone"),
                e.getErrors().stream().map(FieldError::field).toList());
        assertEquals(0, patrons.patronCount());
    }

    @Test
    void updateKeepsWhatIsNotGivenAndCanClearThePhone() {
        Patron asha = patrons.register(MembershipType.STUDENT, "Asha Rao", "asha@example.com", "+91 98450 11111", Set.of());
        patrons.update(asha.getId(), new PatronUpdate("Asha R. Rao", null, null, EnumSet.of(Genre.HISTORY)));
        assertEquals("Asha R. Rao", asha.getName());
        assertEquals("asha@example.com", asha.getEmail());
        assertEquals("+91 98450 11111", asha.getPhone());
        assertEquals(Set.of(Genre.HISTORY), asha.getPreferredGenres());
        patrons.update(asha.getId(), PatronUpdate.phone(""));
        assertNull(asha.getPhone());
    }

    @Test
    void updateRefusesAnEmailUsedByAnotherPatron() {
        t.student("Asha Rao");
        Patron meera = t.standard("Meera Iyer");
        assertThrows(DuplicateException.class, () -> patrons.update(meera.getId(), PatronUpdate.email("asha.rao@example.com")));
        patrons.update(meera.getId(), PatronUpdate.email("MEERA.IYER@example.com")); // own email, other case: fine
    }

    @Test
    void unknownPatronIsNotFound() {
        assertThrows(NotFoundException.class, () -> patrons.get("P-999"));
        assertThrows(NotFoundException.class, () -> patrons.update("P-999", PatronUpdate.phone("")));
    }

    @Test
    void changeMembershipKeepsTheIdAndHistory() {
        t.dune(1);
        Patron asha = t.student("Asha Rao");
        t.lib.lending().checkout(asha.getId(), DUNE, t.central.getId());
        Patron changed = patrons.changeMembership(asha.getId(), MembershipType.FACULTY);
        assertInstanceOf(FacultyPatron.class, changed);
        assertEquals(asha.getId(), changed.getId());
        assertSame(changed, patrons.get(asha.getId()));
        assertEquals(1, patrons.history(asha.getId()).activeLoans().size());
    }

    @Test
    void changeMembershipIsRefusedWhenTooManyBooksAreOut() {
        t.dune(1);
        t.book(HOBBIT, "The Hobbit", "J.R.R. Tolkien", Genre.FANTASY, t.central, 1);
        t.book(CLEAN_CODE, "Clean Code", "Robert C. Martin", Genre.TECHNOLOGY, t.central, 1);
        t.book(TestLibrary.FELLOWSHIP, "Fellowship", "J.R.R. Tolkien", Genre.FANTASY, t.central, 1);
        Patron rahul = t.faculty("Rahul Mehta");
        for (String isbn : List.of(DUNE, HOBBIT, CLEAN_CODE, TestLibrary.FELLOWSHIP)) {
            t.lib.lending().checkout(rahul.getId(), isbn, t.central.getId());
        }
        assertThrows(LimitExceededException.class, () -> patrons.changeMembership(rahul.getId(), MembershipType.STUDENT));
        assertInstanceOf(FacultyPatron.class, patrons.get(rahul.getId()));
    }

    @Test
    void historyIsNewestFirstWithTotals() {
        t.dune(1);
        t.book(HOBBIT, "The Hobbit", "J.R.R. Tolkien", Genre.FANTASY, t.central, 1);
        Patron asha = t.student("Asha Rao");
        Loan first = t.lib.lending().checkout(asha.getId(), DUNE, t.central.getId());
        t.advance(16); // two days late
        t.lib.lending().returnBook(first.getCopyId(), t.central.getId());
        Loan second = t.lib.lending().checkout(asha.getId(), HOBBIT, t.central.getId());

        BorrowingHistory history = patrons.history(asha.getId());

        assertEquals(List.of(second, first), history.loans());
        assertEquals(1, history.activeLoans().size());
        assertEquals(1, history.returnedLate());
        assertEquals(new BigDecimal("4.00"), history.totalLateFees());
        assertEquals(2, history.totalBorrowed());
    }
}

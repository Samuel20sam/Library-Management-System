package com.airtribe.library.service;

import com.airtribe.library.TestLibrary;
import com.airtribe.library.event.LibraryEventType;
import com.airtribe.library.exception.DuplicateException;
import com.airtribe.library.exception.InvalidOperationException;
import com.airtribe.library.exception.NotFoundException;
import com.airtribe.library.exception.ValidationException;
import com.airtribe.library.model.Book;
import com.airtribe.library.model.BookCopy;
import com.airtribe.library.model.CopyStatus;
import com.airtribe.library.model.Genre;
import com.airtribe.library.model.Loan;
import com.airtribe.library.model.Patron;
import com.airtribe.library.model.Reservation;
import com.airtribe.library.model.ReservationStatus;
import com.airtribe.library.search.SearchField;
import org.junit.jupiter.api.Test;

import java.util.List;

import static com.airtribe.library.TestLibrary.CLEAN_CODE;
import static com.airtribe.library.TestLibrary.DUNE;
import static com.airtribe.library.TestLibrary.FELLOWSHIP;
import static com.airtribe.library.TestLibrary.HOBBIT;
import static com.airtribe.library.TestLibrary.ORIENT_EXPRESS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogServiceTest {

    private final TestLibrary t = new TestLibrary();
    private final CatalogService catalog = t.lib.catalog();

    @Test
    void addBookCreatesCopiesAtTheBranchAndPublishesOneEvent() {
        Book dune = t.dune(2);
        List<BookCopy> copies = catalog.copiesOf(dune.getIsbn());
        assertEquals(List.of("C-0001", "C-0002"), copies.stream().map(BookCopy::getId).toList());
        assertTrue(copies.stream().allMatch(c -> c.getBranchId().equals(t.central.getId()) && c.isAvailable()));
        assertEquals(1, t.count(LibraryEventType.BOOK_ADDED));
    }

    @Test
    void addBookWithZeroCopiesNeedsNoBranch() {
        Book book = Book.builder().isbn(DUNE).title("Dune").author("Frank Herbert").publicationYear(1965)
                .genre(Genre.SCIENCE_FICTION).build();
        catalog.addBook(book, null, 0);
        assertTrue(catalog.copiesOf(DUNE).isEmpty());
    }

    @Test
    void duplicateIsbnIsRefusedEvenWhenTypedAsIsbn10() {
        t.dune(1);
        Book again = Book.builder().isbn("0-441-17271-7").title("Dune").author("F").publicationYear(1965)
                .genre(Genre.FICTION).build();
        assertThrows(DuplicateException.class, () -> catalog.addBook(again, t.central.getId(), 1));
    }

    @Test
    void addBookRefusesBadCopyCountAndUnknownBranchWithoutSavingTheBook() {
        Book book = Book.builder().isbn(DUNE).title("Dune").author("F").publicationYear(1965).genre(Genre.FICTION).build();
        assertThrows(ValidationException.class, () -> catalog.addBook(book, t.central.getId(), 51));
        assertThrows(NotFoundException.class, () -> catalog.addBook(book, "BR-99", 1));
        assertTrue(catalog.findBook(DUNE).isEmpty());
    }

    @Test
    void updateChangesOnlyTheGivenFields() {
        t.dune(1);
        Book updated = catalog.updateBook("0-441-17271-7", new BookUpdate("Dune (Deluxe)", null, 1966, null));
        assertEquals("Dune (Deluxe)", updated.getTitle());
        assertEquals("Frank Herbert", updated.getAuthor());
        assertEquals(1966, updated.getPublicationYear());
        assertEquals(Genre.SCIENCE_FICTION, updated.getGenre());
        assertEquals(1, t.count(LibraryEventType.BOOK_UPDATED));
    }

    @Test
    void invalidUpdateLeavesTheBookUnchanged() {
        t.dune(1);
        ValidationException e = assertThrows(ValidationException.class,
                () -> catalog.updateBook(DUNE, new BookUpdate("New title", " ", 1200, null)));
        assertEquals(2, e.getErrors().size());
        assertEquals("Dune", catalog.getBook(DUNE).getTitle());
    }

    @Test
    void updateWithSameValuesPublishesNothing() {
        t.dune(1);
        catalog.updateBook(DUNE, new BookUpdate("Dune", null, null, Genre.SCIENCE_FICTION));
        assertEquals(0, t.count(LibraryEventType.BOOK_UPDATED));
    }

    @Test
    void removeBookIsRefusedWhileACopyIsBorrowed() {
        t.dune(1);
        Patron asha = t.student("Asha Rao");
        t.lib.lending().checkout(asha.getId(), DUNE, t.central.getId());
        InvalidOperationException e = assertThrows(InvalidOperationException.class, () -> catalog.removeBook(DUNE));
        assertTrue(e.getMessage().contains("1 copy is borrowed or in transit"));
        assertFalse(catalog.copiesOf(DUNE).isEmpty());
    }

    @Test
    void removeBookDeletesCopiesAndCancelsReservationsWithANotice() {
        t.dune(1);
        Patron asha = t.student("Asha Rao");
        Patron meera = t.standard("Meera Iyer");
        Loan loan = t.lib.lending().checkout(asha.getId(), DUNE, t.central.getId());
        Reservation reservation = t.lib.reservations().reserve(meera.getId(), DUNE, t.central.getId());
        t.lib.lending().returnBook(loan.getCopyId(), t.central.getId()); // now on hold for Meera

        catalog.removeBook(DUNE);

        assertEquals(ReservationStatus.CANCELLED, reservation.getStatus());
        assertTrue(catalog.findBook(DUNE).isEmpty());
        assertEquals(0, t.lib.inventory().summary().copies().total());
        assertEquals("Reservation cancelled", t.lib.notifications().inbox(meera.getId()).get(0).getSubject());
    }

    @Test
    void addCopiesGoToTheFirstWaitingPatronAtThatBranch() {
        t.dune(1);
        Patron asha = t.student("Asha Rao");
        Patron meera = t.standard("Meera Iyer");
        t.lib.lending().checkout(asha.getId(), DUNE, t.central.getId());
        t.lib.reservations().reserve(meera.getId(), DUNE, t.central.getId());

        List<BookCopy> added = catalog.addCopies(DUNE, t.central.getId(), 2);

        assertEquals(CopyStatus.ON_HOLD, added.get(0).getStatus());
        assertTrue(added.get(0).isHeldFor(meera.getId()));
        assertEquals(CopyStatus.AVAILABLE, added.get(1).getStatus());
    }

    @Test
    void removeCopyOnlyForAnAvailableCopy() {
        t.dune(2);
        Patron asha = t.student("Asha Rao");
        Loan loan = t.lib.lending().checkout(asha.getId(), DUNE, t.central.getId());
        assertThrows(InvalidOperationException.class, () -> catalog.removeCopy(loan.getCopyId()));
        catalog.removeCopy("c-0002");
        assertEquals(1, catalog.copiesOf(DUNE).size());
    }

    @Test
    void getBookExplainsBadOrUnknownIsbn() {
        assertThrows(ValidationException.class, () -> catalog.getBook("12345"));
        NotFoundException e = assertThrows(NotFoundException.class, () -> catalog.getBook(DUNE));
        assertEquals("Book with ISBN 9780441172719 not found", e.getMessage());
    }

    @Test
    void searchRanksBestMatchFirstAndThenByTitle() {
        t.book(HOBBIT, "The Hobbit", "J.R.R. Tolkien", Genre.FANTASY, t.central, 1);
        t.book(FELLOWSHIP, "The Fellowship of the Ring", "J.R.R. Tolkien", Genre.FANTASY, t.central, 1);
        t.book(ORIENT_EXPRESS, "Murder on the Orient Express", "Agatha Christie", Genre.MYSTERY, t.central, 1);
        t.book(CLEAN_CODE, "Clean Code", "Robert C. Martin", Genre.TECHNOLOGY, t.central, 1);

        assertEquals(List.of("The Fellowship of the Ring", "The Hobbit"),
                titles(catalog.search(SearchField.AUTHOR, "tolkien")));
        assertEquals(List.of("The Hobbit"), titles(catalog.search(SearchField.TITLE, "hobbit")));
        assertEquals(List.of("The Fellowship of the Ring", "The Hobbit", "Murder on the Orient Express"),
                titles(catalog.search(SearchField.ANY, "the")), "titles starting with 'the' rank above a word match");
        assertEquals(List.of("Clean Code"), titles(catalog.search(SearchField.ANY, "9780132350884")));
        assertTrue(catalog.search(SearchField.ANY, "dune").isEmpty());
        assertThrows(ValidationException.class, () -> catalog.search(SearchField.TITLE, " "));
    }

    @Test
    void listBooksIsSortedByTitle() {
        t.book(HOBBIT, "The Hobbit", "J.R.R. Tolkien", Genre.FANTASY, t.central, 1);
        t.book(CLEAN_CODE, "Clean Code", "Robert C. Martin", Genre.TECHNOLOGY, t.central, 1);
        assertEquals(List.of("Clean Code", "The Hobbit"), titles(catalog.listBooks()));
    }

    private static List<String> titles(List<Book> books) {
        return books.stream().map(Book::getTitle).toList();
    }
}

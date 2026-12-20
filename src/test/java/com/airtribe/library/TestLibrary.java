package com.airtribe.library;

import com.airtribe.library.app.LibrarySystem;
import com.airtribe.library.event.LibraryEvent;
import com.airtribe.library.event.LibraryEventType;
import com.airtribe.library.model.Book;
import com.airtribe.library.model.Branch;
import com.airtribe.library.model.Genre;
import com.airtribe.library.model.MembershipType;
import com.airtribe.library.model.Patron;
import com.airtribe.library.util.LibraryClock;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * A fresh library for one test: a fixed date ({@link #TODAY}), two branches, and helpers to add
 * books and patrons. Every event is recorded in {@link #events}.
 */
public final class TestLibrary {

    public static final LocalDate TODAY = LocalDate.of(2026, 12, 1);

    public static final String DUNE = "9780441172719";
    public static final String FOUNDATION = "9780553293357";
    public static final String HOBBIT = "9780547928227";
    public static final String FELLOWSHIP = "9780547928210";
    public static final String TWO_TOWERS = "9780547928203";
    public static final String CLEAN_CODE = "9780132350884";
    public static final String ORIENT_EXPRESS = "9780062693662";
    public static final String MARTIAN = "9780553418026";

    public final LibrarySystem lib = new LibrarySystem(LibraryClock.fixed(TODAY));
    public final List<LibraryEvent> events = new ArrayList<>();
    public final Branch central;
    public final Branch riverside;

    public TestLibrary() {
        lib.events().subscribe(events::add);
        central = lib.branches().addBranch("Central Library", "12 MG Road");
        riverside = lib.branches().addBranch("Riverside Branch", "4 River Street");
    }

    public Book book(String isbn, String title, String author, Genre genre, Branch branch, int copies) {
        Book book = Book.builder().isbn(isbn).title(title).author(author).publicationYear(2000).genre(genre).build();
        return lib.catalog().addBook(book, branch.getId(), copies);
    }

    public Book dune(int copiesAtCentral) {
        return book(DUNE, "Dune", "Frank Herbert", Genre.SCIENCE_FICTION, central, copiesAtCentral);
    }

    public Patron student(String name) {
        return patron(MembershipType.STUDENT, name);
    }

    public Patron faculty(String name) {
        return patron(MembershipType.FACULTY, name);
    }

    public Patron standard(String name) {
        return patron(MembershipType.STANDARD, name);
    }

    public Patron patron(MembershipType type, String name) {
        String email = name.toLowerCase(Locale.ROOT).replace(' ', '.') + "@example.com";
        return lib.patrons().register(type, name, email, null, Set.of());
    }

    public LocalDate today() {
        return lib.clock().today();
    }

    public void advance(int days) {
        lib.calendar().advanceDays(days);
    }

    public List<LibraryEventType> eventTypes() {
        return events.stream().map(LibraryEvent::type).toList();
    }

    public long count(LibraryEventType type) {
        return events.stream().filter(e -> e.type() == type).count();
    }
}

package com.airtribe.library.app;

import com.airtribe.library.model.Book;
import com.airtribe.library.model.BookCopy;
import com.airtribe.library.model.Branch;
import com.airtribe.library.model.Genre;
import com.airtribe.library.model.Loan;
import com.airtribe.library.model.MembershipType;
import com.airtribe.library.model.Patron;
import com.airtribe.library.service.CatalogService;
import com.airtribe.library.service.LendingService;
import com.airtribe.library.util.LibraryClock;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A ready-made library so the menu has something to show: 3 branches, 28 books, 6 patrons and
 * two months of borrowing history. Everything goes through the normal services (no shortcuts),
 * so the data obeys the same rules as anything typed in the menu. To build a history, the clock
 * is moved back {@value #HISTORY_DAYS} days and then forward again to today.
 *
 * <p>The people and email addresses are made up ({@code example.com} is a reserved domain).
 */
public final class SampleData {

    static final int HISTORY_DAYS = 60;

    private final LibrarySystem system;
    private final Map<String, String> isbnByKey = new HashMap<>();
    private final Map<String, Patron> patrons = new HashMap<>();
    private final Map<String, Loan> loans = new HashMap<>();
    private Branch central;
    private Branch riverside;
    private Branch hillview;

    private SampleData(LibrarySystem system) {
        this.system = system;
    }

    public static void load(LibrarySystem system) {
        new SampleData(system).loadAll();
    }

    private void loadAll() {
        LibraryClock clock = system.clock();
        clock.rewindDays(HISTORY_DAYS);
        branches();
        books();
        patrons();
        history(clock);
    }

    private void branches() {
        central = system.branches().addBranch("Central Library", "12 MG Road");
        riverside = system.branches().addBranch("Riverside Branch", "4 River Street");
        hillview = system.branches().addBranch("Hillview Branch", "27 Hill Road");
    }

    private void books() {
        // key, ISBN, title, author, year, genre, copies at Central / Riverside / Hillview
        book("clean-code", "978-0-13-235088-4", "Clean Code", "Robert C. Martin", 2008, Genre.TECHNOLOGY, 2, 1, 0);
        book("effective-java", "978-0-13-468599-1", "Effective Java", "Joshua Bloch", 2018, Genre.TECHNOLOGY, 1, 0, 1);
        book("design-patterns", "978-0-201-63361-0", "Design Patterns: Elements of Reusable Object-Oriented Software",
                "Erich Gamma, Richard Helm, Ralph Johnson, John Vlissides", 1994, Genre.TECHNOLOGY, 1, 0, 0);
        book("head-first", "978-0-596-00712-6", "Head First Design Patterns", "Eric Freeman, Elisabeth Robson",
                2004, Genre.TECHNOLOGY, 0, 1, 0);
        book("pragmatic", "978-0-201-61622-4", "The Pragmatic Programmer", "Andrew Hunt, David Thomas", 1999,
                Genre.TECHNOLOGY, 1, 0, 1);
        book("refactoring", "978-0-13-475759-9", "Refactoring", "Martin Fowler", 2018, Genre.TECHNOLOGY, 1, 0, 0);
        book("dune", "978-0-441-17271-9", "Dune", "Frank Herbert", 1965, Genre.SCIENCE_FICTION, 2, 0, 1);
        book("foundation", "978-0-553-29335-7", "Foundation", "Isaac Asimov", 1951, Genre.SCIENCE_FICTION, 0, 1, 0);
        book("martian", "978-0-553-41802-6", "The Martian", "Andy Weir", 2014, Genre.SCIENCE_FICTION, 1, 0, 0);
        book("enders-game", "978-0-8125-5070-2", "Ender's Game", "Orson Scott Card", 1985, Genre.SCIENCE_FICTION, 0, 1, 0);
        book("1984", "978-0-451-52493-5", "Nineteen Eighty-Four", "George Orwell", 1949, Genre.FICTION, 1, 1, 0);
        book("hobbit", "978-0-547-92822-7", "The Hobbit", "J.R.R. Tolkien", 1937, Genre.FANTASY, 1, 0, 1);
        book("fellowship", "978-0-547-92821-0", "The Fellowship of the Ring", "J.R.R. Tolkien", 1954, Genre.FANTASY, 1, 0, 0);
        book("two-towers", "978-0-547-92820-3", "The Two Towers", "J.R.R. Tolkien", 1954, Genre.FANTASY, 0, 0, 1);
        book("harry-potter", "978-0-7475-3269-9", "Harry Potter and the Philosopher's Stone", "J.K. Rowling", 1997,
                Genre.FANTASY, 1, 0, 0);
        book("orient-express", "978-0-06-269366-2", "Murder on the Orient Express", "Agatha Christie", 1934,
                Genre.MYSTERY, 1, 0, 1);
        book("and-then", "978-0-06-207348-8", "And Then There Were None", "Agatha Christie", 1939, Genre.MYSTERY, 0, 1, 0);
        book("roger-ackroyd", "978-0-06-207356-3", "The Murder of Roger Ackroyd", "Agatha Christie", 1926,
                Genre.MYSTERY, 1, 0, 0);
        book("hound", "978-0-14-103243-6", "The Hound of the Baskervilles", "Arthur Conan Doyle", 1902, Genre.MYSTERY, 1, 0, 0);
        book("sapiens", "978-0-06-231609-7", "Sapiens: A Brief History of Humankind", "Yuval Noah Harari", 2014,
                Genre.HISTORY, 1, 1, 0);
        book("brief-history", "978-0-553-38016-3", "A Brief History of Time", "Stephen Hawking", 1988, Genre.SCIENCE, 0, 0, 1);
        book("cosmos", "978-0-345-53943-4", "Cosmos", "Carl Sagan", 1980, Genre.SCIENCE, 1, 0, 0);
        book("atomic-habits", "978-0-7352-1129-2", "Atomic Habits", "James Clear", 2018, Genre.SELF_HELP, 2, 0, 0);
        book("mockingbird", "978-0-06-112008-4", "To Kill a Mockingbird", "Harper Lee", 1960, Genre.FICTION, 0, 1, 0);
        book("pride", "978-0-14-143951-8", "Pride and Prejudice", "Jane Austen", 1813, Genre.ROMANCE, 0, 0, 1);
        book("alchemist", "978-0-06-231500-7", "The Alchemist", "Paulo Coelho", 1988, Genre.FICTION, 1, 0, 0);
        book("wings-of-fire", "978-81-7371-146-6", "Wings of Fire", "A.P.J. Abdul Kalam", 1999, Genre.BIOGRAPHY, 1, 0, 0);
        book("steve-jobs", "978-1-4516-4853-9", "Steve Jobs", "Walter Isaacson", 2011, Genre.BIOGRAPHY, 0, 1, 0);
    }

    private void patrons() {
        patron("asha", MembershipType.STUDENT, "Asha Rao", "asha.rao@example.com", "+91 98450 11111",
                EnumSet.of(Genre.FANTASY, Genre.SCIENCE_FICTION));
        patron("rahul", MembershipType.FACULTY, "Rahul Mehta", "rahul.mehta@example.com", "+91 98450 22222",
                EnumSet.of(Genre.TECHNOLOGY, Genre.SCIENCE));
        patron("meera", MembershipType.STANDARD, "Meera Iyer", "meera.iyer@example.com", null, EnumSet.of(Genre.MYSTERY));
        patron("karan", MembershipType.STUDENT, "Karan Singh", "karan.singh@example.com", "+91 98450 44444",
                EnumSet.of(Genre.TECHNOLOGY));
        patron("priya", MembershipType.STANDARD, "Priya Nair", "priya.nair@example.com", null,
                EnumSet.of(Genre.HISTORY, Genre.BIOGRAPHY));
        patron("arjun", MembershipType.STANDARD, "Arjun Das", "arjun.das@example.com", null, Set.of());
    }

    /** Two months of borrowing, ending today. Returns are on time except where noted. */
    private void history(LibraryClock clock) {
        // Day 0 (60 days ago)
        borrow("asha", "hobbit", central);
        borrow("karan", "clean-code", central);
        borrow("rahul", "design-patterns", central);
        borrow("meera", "orient-express", central);
        borrow("priya", "sapiens", central);

        clock.advanceDays(12); // day 12
        giveBack("asha", "hobbit", central);
        giveBack("karan", "clean-code", central);
        giveBack("meera", "orient-express", central);
        giveBack("priya", "sapiens", central);
        borrow("asha", "dune", central);
        borrow("karan", "effective-java", central);
        borrow("meera", "and-then", riverside);
        borrow("priya", "steve-jobs", riverside);

        clock.advanceDays(12); // day 24
        giveBack("asha", "dune", central);
        giveBack("karan", "effective-java", central);
        giveBack("meera", "and-then", riverside);
        giveBack("priya", "steve-jobs", riverside);
        giveBack("rahul", "design-patterns", central);
        borrow("asha", "fellowship", central);
        borrow("karan", "dune", central);
        borrow("rahul", "clean-code", central);
        borrow("rahul", "refactoring", central);
        borrow("meera", "hound", central);
        borrow("priya", "wings-of-fire", central);

        clock.advanceDays(12); // day 36
        giveBack("asha", "fellowship", central);
        giveBack("karan", "dune", central);
        giveBack("rahul", "clean-code", central);
        giveBack("rahul", "refactoring", central);
        giveBack("meera", "hound", central);
        giveBack("priya", "wings-of-fire", central);
        borrow("meera", "1984", central); // Standard: 21 days, so due on day 57: overdue today

        clock.advanceDays(12); // day 48
        borrow("karan", "pragmatic", central);
        borrow("rahul", "brief-history", hillview);

        clock.advanceDays(7); // day 55
        borrow("asha", "harry-potter", central); // the only copy
        borrow("asha", "foundation", riverside);  // the only copy
        borrow("karan", "head-first", riverside);
        borrow("priya", "cosmos", central);

        clock.advanceDays(3); // day 58
        system.reservations().reserve(id("arjun"), isbn("harry-potter"), central.getId());

        clock.advanceDays(1); // day 59: a Dune copy travels from Hillview to Central
        BookCopy hillviewDune = system.catalog().copiesOf(isbn("dune")).stream()
                .filter(copy -> copy.getBranchId().equals(hillview.getId()))
                .findFirst().orElseThrow();
        system.branches().transferCopy(hillviewDune.getId(), central.getId());

        clock.advanceDays(1); // day 60: today
        if (clock.offsetDays() != 0) {
            throw new IllegalStateException("sample history must end today");
        }
    }

    private void book(String key, String isbn, String title, String author, int year, Genre genre,
                      int atCentral, int atRiverside, int atHillview) {
        CatalogService catalog = system.catalog();
        Book book = Book.builder().isbn(isbn).title(title).author(author).publicationYear(year).genre(genre).build();
        Branch first = atCentral > 0 ? central : atRiverside > 0 ? riverside : hillview;
        int firstCount = atCentral > 0 ? atCentral : atRiverside > 0 ? atRiverside : atHillview;
        catalog.addBook(book, first.getId(), firstCount);
        if (first == central && atRiverside > 0) {
            catalog.addCopies(book.getIsbn(), riverside.getId(), atRiverside);
        }
        if (first != hillview && atHillview > 0) {
            catalog.addCopies(book.getIsbn(), hillview.getId(), atHillview);
        }
        isbnByKey.put(key, book.getIsbn());
    }

    private void patron(String key, MembershipType type, String name, String email, String phone, Set<Genre> genres) {
        patrons.put(key, system.patrons().register(type, name, email, phone, genres));
    }

    private void borrow(String patronKey, String bookKey, Branch branch) {
        LendingService lending = system.lending();
        loans.put(patronKey + "/" + bookKey, lending.checkout(id(patronKey), isbn(bookKey), branch.getId()));
    }

    private void giveBack(String patronKey, String bookKey, Branch branch) {
        Loan loan = loans.get(patronKey + "/" + bookKey);
        system.lending().returnBook(loan.getCopyId(), branch.getId());
    }

    private String id(String patronKey) {
        return patrons.get(patronKey).getId();
    }

    private String isbn(String bookKey) {
        return isbnByKey.get(bookKey);
    }

    /** The keys used above, for tests. */
    static List<String> patronKeys() {
        return List.of("asha", "rahul", "meera", "karan", "priya", "arjun");
    }
}

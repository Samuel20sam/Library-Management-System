package com.airtribe.library.cli;

import com.airtribe.library.app.LibrarySystem;
import com.airtribe.library.exception.LibraryException;
import com.airtribe.library.model.Book;
import com.airtribe.library.model.BookCopy;
import com.airtribe.library.model.Branch;
import com.airtribe.library.model.Genre;
import com.airtribe.library.model.Loan;
import com.airtribe.library.model.MembershipType;
import com.airtribe.library.model.Patron;
import com.airtribe.library.model.Reservation;
import com.airtribe.library.model.Transfer;
import com.airtribe.library.recommendation.Recommendation;
import com.airtribe.library.recommendation.RecommendationType;
import com.airtribe.library.search.SearchField;
import com.airtribe.library.service.BookUpdate;
import com.airtribe.library.service.BorrowingHistory;
import com.airtribe.library.service.CalendarService.DayReport;
import com.airtribe.library.service.InventoryService.Summary;
import com.airtribe.library.service.PatronUpdate;
import com.airtribe.library.service.ReturnReceipt;
import com.airtribe.library.util.LibraryClock;
import com.airtribe.library.util.Text;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.PrintStream;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * A scripted walk through every feature, on a fresh library whose date starts at
 * {@link #START_DATE}, so the output is the same on every run. Each call is printed with
 * {@code >}, then the [event] and [notify] lines it caused, then its result or its error.
 */
public final class GuidedDemo {

    public static final LocalDate START_DATE = LocalDate.of(2026, 12, 1);
    private static final Logger log = LoggerFactory.getLogger(GuidedDemo.class);

    private final PrintStream out;
    private LibrarySystem lib;
    private ConsoleFeed feed;
    private Branch central;
    private Branch riverside;
    private Book dune;
    private Book foundation;
    private Book hobbit;
    private Book fellowship;
    private Book cleanCode;
    private Book orientExpress;
    private Patron asha;
    private Patron rahul;
    private Patron meera;
    private Patron karan;

    public GuidedDemo(PrintStream out) {
        this.out = Objects.requireNonNull(out);
    }

    public void run() {
        lib = new LibrarySystem(LibraryClock.fixed(START_DATE));
        feed = new ConsoleFeed(out);
        lib.events().subscribeFirst(feed);
        lib.notifications().addChannel(feed);
        log.info("Guided demo started");
        out.println("Guided demo: a new, empty library whose date starts at " + START_DATE + ".");
        out.println("'>' lines are calls. [event] lines come from the event listeners (Observer pattern),");
        out.println("[notify] lines are notifications to patrons, and ERROR lines are refused requests.");

        Loan[] ashaLoans = new Loan[3];
        booksAndBranches();
        search();
        patrons();
        Loan rahulDune = lending(ashaLoans);
        Loan meeraFoundation = branchesAndTransfers();
        Loan meeraDune = reservations(ashaLoans[0], rahulDune);
        lateReturnsAndRenewals(ashaLoans[1], ashaLoans[2], meeraFoundation, meeraDune);
        inventory();
        history();
        recommendations();
        observer();

        out.println();
        out.println("Demo finished. The demo library's date is now " + lib.clock().today() + ".");
        log.info("Guided demo finished");
    }

    private void booksAndBranches() {
        section("Step 1: Branches and books (add, update, remove)");
        central = step("addBranch(\"Central Library\", \"12 MG Road\")",
                () -> lib.branches().addBranch("Central Library", "12 MG Road"), Branch::toString);
        riverside = step("addBranch(\"Riverside Branch\", \"4 River Street\")",
                () -> lib.branches().addBranch("Riverside Branch", "4 River Street"), Branch::toString);
        dune = addBook("978-0-441-17271-9", "Dune", "Frank Herbert", 1965, Genre.SCIENCE_FICTION, central, 2);
        foundation = addBook("978-0-553-29335-7", "Foundation", "Isaac Asimov", 1951, Genre.SCIENCE_FICTION, riverside, 1);
        hobbit = addBook("978-0-547-92822-7", "The Hobbit", "J.R.R. Tolkien", 1937, Genre.FANTASY, central, 1);
        fellowship = addBook("978-0-547-92821-0", "The Fellowship of the Ring", "J.R.R. Tolkien", 1954, Genre.FANTASY, riverside, 1);
        cleanCode = addBook("978-0-13-235088-4", "Clean Code", "Robert C. Martin", 2008, Genre.TECHNOLOGY, central, 2);
        orientExpress = addBook("978-0-06-269366-2", "Murder on the Orient Express", "Agatha Christie", 1934,
                Genre.MYSTERY, central, 1);
        Book atomicHabits = addBook("978-0-7352-1129-2", "Atomic Habits", "James Clear", 2018, Genre.SELF_HELP, central, 1);

        say("Every problem in a request is reported at once:");
        step("Book.builder().isbn(\"978-0-00-000000-1\").title(\" \").author(\"\").publicationYear(1200).build()",
                () -> Book.builder().isbn("978-0-00-000000-1").title(" ").author("").publicationYear(1200)
                        .genre(Genre.FICTION).build(), Book::toString);
        say("The ISBN-10 of Dune is converted to its ISBN-13, so it is caught as a duplicate:");
        step("addBook(ISBN \"0-441-17271-7\", \"Dune\")", () -> lib.catalog().addBook(Book.builder().isbn("0-441-17271-7")
                .title("Dune").author("Frank Herbert").publicationYear(1965).genre(Genre.SCIENCE_FICTION).build(),
                central.getId(), 1), Book::toString);
        hobbit = step("updateBook(The Hobbit, title = \"The Hobbit, or There and Back Again\")",
                () -> lib.catalog().updateBook(hobbit.getIsbn(), BookUpdate.title("The Hobbit, or There and Back Again")),
                Book::toString);
        step("removeBook(Atomic Habits)", () -> lib.catalog().removeBook(atomicHabits.getIsbn()), b -> "removed " + b);
    }

    private void search() {
        section("Step 2: Search by title, author or ISBN");
        searchFor(SearchField.TITLE, "dune");
        searchFor(SearchField.AUTHOR, "tolkien");
        searchFor(SearchField.ISBN, "0-441-17271-7");
        searchFor(SearchField.ISBN, "0553293");
        searchFor(SearchField.ANY, "christie");
        searchFor(SearchField.ANY, "harry potter");
    }

    private void patrons() {
        section("Step 3: Patrons (Factory pattern, polymorphism)");
        asha = register(MembershipType.STUDENT, "Asha Rao", "asha.rao@example.com", "+91 98450 11111",
                EnumSet.of(Genre.FANTASY, Genre.SCIENCE_FICTION));
        rahul = register(MembershipType.FACULTY, "Rahul Mehta", "rahul.mehta@example.com", null, EnumSet.of(Genre.TECHNOLOGY));
        meera = register(MembershipType.STANDARD, "Meera Iyer", "meera.iyer@example.com", null, EnumSet.of(Genre.MYSTERY));
        say("PatronFactory picked the subclass; LendingService only asks the Patron for its rules.");
        step("register(STANDARD, \"Someone Else\", \"ASHA.RAO@example.com\")", () -> lib.patrons().register(
                MembershipType.STANDARD, "Someone Else", "ASHA.RAO@example.com", null, Set.of()), Patron::toString);
        step("register(STANDARD, name \"\", email \"not-an-email\", phone \"12\")", () -> lib.patrons().register(
                MembershipType.STANDARD, "", "not-an-email", "12", Set.of()), Patron::toString);
        meera = step("update(Meera, phone = \"+91 98450 33333\")",
                () -> lib.patrons().update(meera.getId(), PatronUpdate.phone("+91 98450 33333")),
                p -> p + ", phone " + p.getPhone());
    }

    private Loan lending(Loan[] ashaLoans) {
        section("Step 4: Checkout (limits come from the patron's subclass)");
        ashaLoans[0] = checkout(asha, dune, central);
        ashaLoans[1] = checkout(asha, cleanCode, central);
        ashaLoans[2] = checkout(asha, hobbit, central);
        say("A student may have 3 books:");
        checkout(asha, orientExpress, central);
        Loan rahulDune = checkout(rahul, dune, central);
        say("Both Dune copies are out now, and Foundation is only at Riverside:");
        checkout(meera, dune, central);
        checkout(meera, foundation, central);
        return rahulDune;
    }

    private Loan branchesAndTransfers() {
        section("Step 5: Multi-branch: transfer a copy");
        BookCopy copy = lib.catalog().copiesOf(foundation.getIsbn()).get(0);
        Transfer transfer = step("transferCopy(" + copy.getId() + " Foundation, Central Library)",
                () -> lib.branches().transferCopy(copy.getId(), central.getId()),
                t -> t.getId() + " " + t.getStatus().label());
        printSummary();
        say("While it travels it cannot be lent:");
        checkout(meera, foundation, central);
        step("receiveTransfer(" + transfer.getId() + ")", () -> lib.branches().receiveTransfer(transfer.getId()),
                t -> t.getId() + " " + t.getStatus().label() + " on " + t.getReceivedOn());
        return checkout(meera, foundation, central);
    }

    private Loan reservations(Loan ashaDune, Loan rahulDune) {
        section("Step 6: Reservations and notifications (Observer pattern)");
        reserve(meera, dune, central);
        karan = register(MembershipType.STUDENT, "Karan Singh", "karan.singh@example.com", null, EnumSet.of(Genre.TECHNOLOGY));
        reserve(karan, dune, central);
        reserve(meera, dune, central);
        say("Asha returns Dune. The copy is held for Meera, first in the queue, and she is notified:");
        giveBack(ashaDune, central);
        say("Karan is second, so the held copy is not his:");
        checkout(karan, dune, central);
        Loan meeraDune = checkout(meera, dune, central);
        say("Rahul returns the other copy; it is held for Karan for "
                + Text.plural(lib.reservations().holdDays(), "day", "days") + ":");
        giveBack(rahulDune, central);
        say("Karan does not collect it. Four days later the hold expires and he is told:");
        advance(4);
        step("queueFor(Dune)", () -> lib.reservations().queueFor(dune.getIsbn()),
                queue -> queue.isEmpty() ? "the queue is empty; the copy is back on the shelf" : queue.toString());
        inbox(karan);
        return meeraDune;
    }

    private void lateReturnsAndRenewals(Loan ashaClean, Loan ashaHobbit, Loan meeraFoundation, Loan meeraDune) {
        section("Step 7: Overdue loans, late fees and renewals");
        say("Twelve more days. Asha's two books were due " + ashaClean.getDueDate() + ":");
        advance(12);
        checkout(asha, fellowship, riverside);
        giveBack(ashaHobbit, central);
        say("A copy returned at another branch now belongs to that branch:");
        giveBack(ashaClean, riverside);
        renew(meeraFoundation);
        reserve(karan, foundation, central);
        say("Karan is now waiting for Foundation, so Meera cannot renew it again:");
        renew(meeraFoundation);
        renew(meeraDune);
    }

    private void inventory() {
        section("Step 8: Inventory: available and borrowed books");
        printSummary();
        step("availableBooks(Central Library)", () -> lib.inventory().availableBooks(central.getId()),
                list -> list.stream().map(a -> Text.quote(a.book().getTitle()) + " x" + a.copies().available())
                        .collect(Collectors.joining(", ")));
        step("borrowedBooks()", () -> lib.inventory().borrowedBooks(),
                list -> list.stream().map(a -> Text.quote(a.book().getTitle()) + " x" + a.copies().borrowed())
                        .collect(Collectors.joining(", ")));
    }

    private void history() {
        section("Step 9: Borrowing history");
        BorrowingHistory history = step("history(Asha Rao)", () -> lib.patrons().history(asha.getId()),
                h -> h.totalBorrowed() + " loans, " + h.returnedLate() + " returned late, late fees "
                        + Text.money(h.totalLateFees()));
        if (history != null) {
            LocalDate today = lib.clock().today();
            TablePrinter.print(this::indent, List.of("Loan", "Title", "Borrowed", "Due", "Returned", "Status", "Late fee"),
                    history.loans().stream().map(l -> List.of(l.getId(), l.getBookTitle(), l.getCheckoutDate().toString(),
                            l.getDueDate().toString(), l.getReturnDate() == null ? "-" : l.getReturnDate().toString(),
                            l.statusOn(today).label(), Text.money(l.getLateFee()))).toList());
        }
    }

    private void recommendations() {
        section("Step 10: Recommendations (Strategy, Template Method and Composite patterns)");
        for (RecommendationType type : RecommendationType.values()) {
            recommend(asha, type);
        }
        say("A new patron with no history or preferences gets the popular books:");
        Patron arjun = register(MembershipType.STANDARD, "Arjun Das", "arjun.das@example.com", null, Set.of());
        recommend(arjun, RecommendationType.HYBRID);
    }

    private void observer() {
        section("Step 11: Observer: listeners come and go");
        say("Events so far: " + lib.activityLog().counts());
        say("Unsubscribing the console listener: the next call prints no [event] line,");
        say("but the activity log (another listener) still records it.");
        lib.events().unsubscribe(feed);
        int before = lib.activityLog().total();
        register(MembershipType.STANDARD, "Quiet Reader", "quiet.reader@example.com", null, Set.of());
        say("Activity log total: " + before + " -> " + lib.activityLog().total());
        lib.events().subscribeFirst(feed);
    }

    // ---- helpers ----------------------------------------------------------------------------

    private Book addBook(String isbn, String title, String author, int year, Genre genre, Branch branch, int copies) {
        return step("addBook(\"" + title + "\", " + Text.plural(copies, "copy", "copies") + " at " + branch.getName() + ")",
                () -> lib.catalog().addBook(Book.builder().isbn(isbn).title(title).author(author).publicationYear(year)
                        .genre(genre).build(), branch.getId(), copies),
                book -> book + " [" + book.getIsbn() + "]");
    }

    private void searchFor(SearchField field, String query) {
        step("search(" + field + ", \"" + query + "\")", () -> lib.catalog().search(field, query),
                books -> books.isEmpty() ? "no match" : Text.plural(books.size(), "book", "books") + ": "
                        + books.stream().map(b -> Text.quote(b.getTitle())).collect(Collectors.joining(", ")));
    }

    private Patron register(MembershipType type, String name, String email, String phone, Set<Genre> genres) {
        return step("register(" + type + ", \"" + name + "\")",
                () -> lib.patrons().register(type, name, email, phone, genres),
                p -> p + " is a " + p.getClass().getSimpleName() + ": " + Formats.limits(p));
    }

    private Loan checkout(Patron patron, Book book, Branch branch) {
        return step("checkout(" + patron.getName() + ", " + Text.quote(book.getTitle()) + ", " + branch.getName() + ")",
                () -> lib.lending().checkout(patron.getId(), book.getIsbn(), branch.getId()),
                loan -> loan.getId() + ": copy " + loan.getCopyId() + ", due " + loan.getDueDate());
    }

    private void giveBack(Loan loan, Branch branch) {
        step("returnBook(" + loan.getCopyId() + " " + Text.quote(loan.getBookTitle()) + ", " + branch.getName() + ")",
                () -> lib.lending().returnBook(loan.getCopyId(), branch.getId()), this::describe);
    }

    private void renew(Loan loan) {
        step("renew(" + loan.getId() + " " + Text.quote(loan.getBookTitle()) + ")",
                () -> lib.lending().renew(loan.getId()),
                l -> "due " + l.getDueDate() + " (renewal " + l.getRenewals() + ")");
    }

    private void reserve(Patron patron, Book book, Branch branch) {
        step("reserve(" + patron.getName() + ", " + Text.quote(book.getTitle()) + ", " + branch.getName() + ")",
                () -> lib.reservations().reserve(patron.getId(), book.getIsbn(), branch.getId()),
                r -> r.getId() + ", position " + lib.reservations().queuePosition(r));
    }

    private void advance(int days) {
        step("advanceDays(" + days + ")", () -> lib.calendar().advanceDays(days),
                (DayReport r) -> "today is " + r.date() + ": " + Text.plural(r.expiredHolds(), "hold", "holds")
                        + " expired, " + Text.plural(r.overdueNotices(), "overdue notice", "overdue notices") + " sent");
    }

    private void recommend(Patron patron, RecommendationType type) {
        step("recommend(" + patron.getName() + ", " + type + ", 3)",
                () -> lib.recommendations().recommend(patron.getId(), type, 3), this::describe);
    }

    private void inbox(Patron patron) {
        step("inbox(" + patron.getName() + ")", () -> lib.notifications().inbox(patron.getId()),
                list -> list.stream().map(n -> n.getDate() + " " + n.getSubject() + ": " + n.getMessage())
                        .collect(Collectors.joining("\n")));
    }

    private void printSummary() {
        List<Summary> summaries = lib.inventory().summaryByBranch();
        TablePrinter.print(this::indent, List.of("Branch", "Titles", "Copies", "Available", "Borrowed", "On hold", "In transit"),
                summaries.stream().map(s -> List.of(s.scope(), String.valueOf(s.titles()), String.valueOf(s.copies().total()),
                        String.valueOf(s.copies().available()), String.valueOf(s.copies().borrowed()),
                        String.valueOf(s.copies().onHold()), String.valueOf(s.copies().inTransit()))).toList());
    }

    private String describe(ReturnReceipt receipt) {
        String timing = receipt.wasLate()
                ? Text.plural(receipt.daysLate(), "day", "days") + " late, late fee " + Text.money(receipt.lateFee())
                : "on time";
        Reservation hold = receipt.heldFor();
        return timing + (hold == null ? "" : "; now on hold for " + hold.getPatronId() + " until " + hold.getHoldExpiresOn());
    }

    private String describe(List<Recommendation> list) {
        if (list.isEmpty()) {
            return "nothing to recommend";
        }
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            Recommendation r = list.get(i);
            text.append(i == 0 ? "" : "\n").append(i + 1).append(". ").append(Text.quote(r.book().getTitle()))
                    .append(String.format(Locale.ROOT, " (score %.2f): ", r.score())).append(r.reason());
        }
        return text.toString();
    }

    private <T> T step(String call, Supplier<T> action, Function<T, String> describe) {
        out.println("> " + call);
        try {
            T result = action.get();
            String text = describe.apply(result);
            if (text != null && !text.isEmpty()) {
                text.lines().forEach(line -> out.println("  -> " + line));
            }
            return result;
        } catch (LibraryException e) {
            log.warn("Demo call '{}' refused [{}]: {}", call, e.getCode(), e.getMessage());
            out.println("  ERROR [" + e.getCode() + "] " + e.getMessage());
            return null;
        }
    }

    private void section(String title) {
        out.println();
        out.println("==================== " + title + " ====================");
    }

    private void say(String text) {
        out.println(text);
    }

    private void indent(String line) {
        out.println("  " + line);
    }
}

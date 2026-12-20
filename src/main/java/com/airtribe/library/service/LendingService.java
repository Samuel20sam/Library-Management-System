package com.airtribe.library.service;

import com.airtribe.library.event.EventPublisher;
import com.airtribe.library.event.LibraryEventType;
import com.airtribe.library.exception.InvalidOperationException;
import com.airtribe.library.exception.LimitExceededException;
import com.airtribe.library.exception.NotAvailableException;
import com.airtribe.library.exception.ValidationException;
import com.airtribe.library.model.Book;
import com.airtribe.library.model.BookCopy;
import com.airtribe.library.model.Branch;
import com.airtribe.library.model.CopyStatus;
import com.airtribe.library.model.Loan;
import com.airtribe.library.model.Patron;
import com.airtribe.library.repository.Repository;
import com.airtribe.library.util.IdGenerator;
import com.airtribe.library.util.Isbn;
import com.airtribe.library.util.LibraryClock;
import com.airtribe.library.util.Text;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * The lending process: checkout, return and renewal. The limits come from the patron object
 * itself ({@code getMaxActiveLoans()}, {@code getLoanPeriodDays()}, {@code calculateLateFee()}),
 * so this class works the same for every membership type (polymorphism).
 */
public class LendingService {

    private final Repository<Patron> patrons;
    private final Repository<Book> books;
    private final Repository<BookCopy> copies;
    private final Repository<Loan> loans;
    private final Repository<Branch> branches;
    private final HoldManager holds;
    private final IdGenerator loanIds;
    private final EventPublisher events;
    private final LibraryClock clock;

    public LendingService(Repository<Patron> patrons, Repository<Book> books, Repository<BookCopy> copies,
                          Repository<Loan> loans, Repository<Branch> branches, HoldManager holds,
                          IdGenerator loanIds, EventPublisher events, LibraryClock clock) {
        this.patrons = Objects.requireNonNull(patrons);
        this.books = Objects.requireNonNull(books);
        this.copies = Objects.requireNonNull(copies);
        this.loans = Objects.requireNonNull(loans);
        this.branches = Objects.requireNonNull(branches);
        this.holds = Objects.requireNonNull(holds);
        this.loanIds = Objects.requireNonNull(loanIds);
        this.events = Objects.requireNonNull(events);
        this.clock = Objects.requireNonNull(clock);
    }

    /**
     * Lends a copy of the book at the branch. A copy held for this patron is used first,
     * otherwise any available copy. Refused when the patron has overdue books, has reached
     * their limit, already has this book, or no copy can be lent here.
     */
    public Loan checkout(String patronId, String isbn, String branchId) {
        Patron patron = patrons.getRequired(patronId, "Patron");
        Book book = findBook(isbn);
        Branch branch = branches.getRequired(branchId, "Branch");
        LocalDate today = clock.today();

        List<Loan> active = activeLoansOf(patron.getId());
        List<Loan> overdue = active.stream().filter(loan -> loan.isOverdue(today)).toList();
        if (!overdue.isEmpty()) {
            throw new InvalidOperationException(patron.getName() + " has " + Text.plural(overdue.size(), "overdue book", "overdue books")
                    + " (" + overdue.stream().map(l -> Text.quote(l.getBookTitle())).collect(Collectors.joining(", "))
                    + "). Return them before borrowing more.");
        }
        if (active.size() >= patron.getMaxActiveLoans()) {
            throw new LimitExceededException(patron.getName() + " already has " + active.size() + " of the "
                    + patron.getMaxActiveLoans() + " books allowed for " + patron.getMembershipType().label() + " members");
        }
        if (active.stream().anyMatch(loan -> loan.getIsbn().equals(book.getIsbn()))) {
            throw new InvalidOperationException(patron.getName() + " already has a copy of " + Text.quote(book.getTitle()));
        }

        List<BookCopy> here = copies.findAll(c -> c.getIsbn().equals(book.getIsbn()) && c.getBranchId().equals(branch.getId()));
        BookCopy copy = here.stream().filter(c -> c.isHeldFor(patron.getId())).findFirst()
                .or(() -> here.stream().filter(BookCopy::isAvailable).findFirst())
                .orElseThrow(() -> notAvailable(book, branch, here));

        copy.markBorrowed();
        Loan loan = new Loan(loanIds.next(), copy.getId(), book.getIsbn(), book.getTitle(), patron.getId(), branch.getId(),
                today, today.plusDays(patron.getLoanPeriodDays()));
        loans.save(loan);
        events.publish(LibraryEventType.BOOK_CHECKED_OUT, patron.getName() + " (" + patron.getId() + ") borrowed "
                + Text.quote(book.getTitle()) + " (copy " + copy.getId() + ") at " + branch.getName()
                + ", due " + loan.getDueDate() + " [" + loan.getId() + "]", patron.getId(), book.getIsbn());
        holds.onCheckout(patron.getId(), copy);
        return loan;
    }

    /**
     * Takes a copy back at a branch. Late returns are charged by the patron's own fee rule. The
     * copy stays at the branch where it was returned, and is offered to the reservation queue.
     */
    public ReturnReceipt returnBook(String copyId, String branchId) {
        BookCopy copy = copies.getRequired(copyId, "Copy");
        Branch branch = branches.getRequired(branchId, "Branch");
        Loan loan = findActiveLoanForCopy(copy.getId()).orElseThrow(() -> new InvalidOperationException(
                "Copy " + copy.getId() + " is not on loan (it is " + copy.getStatus().label() + ")"));
        Patron patron = patrons.getRequired(loan.getPatronId(), "Patron");
        LocalDate today = clock.today();
        long daysLate = loan.daysOverdue(today);
        BigDecimal fee = patron.calculateLateFee(daysLate);
        String previousBranchId = copy.getBranchId();

        loan.close(today, branch.getId(), fee);
        copy.markReturned(branch.getId());

        String timing = daysLate > 0
                ? Text.plural(daysLate, "day", "days") + " late, late fee " + Text.money(fee)
                : "on time";
        String moved = previousBranchId.equals(branch.getId()) ? ""
                : "; the copy now belongs to " + branch.getName() + " (it came from "
                + branches.findById(previousBranchId).map(Branch::getName).orElse(previousBranchId) + ")";
        events.publish(LibraryEventType.BOOK_RETURNED, patron.getName() + " returned " + Text.quote(loan.getBookTitle())
                + " (copy " + copy.getId() + ") at " + branch.getName() + ", " + timing + moved, patron.getId(), loan.getIsbn());
        return new ReturnReceipt(loan, daysLate, fee, holds.offerCopy(copy).orElse(null));
    }

    /**
     * Adds one loan period to the due date. Refused for an overdue loan, after the patron's
     * renewal limit, or when someone is waiting for the book.
     */
    public Loan renew(String loanId) {
        Loan loan = loans.getRequired(loanId, "Loan");
        if (!loan.isActive()) {
            throw new InvalidOperationException("Loan " + loan.getId() + " was already returned on " + loan.getReturnDate());
        }
        Patron patron = patrons.getRequired(loan.getPatronId(), "Patron");
        LocalDate today = clock.today();
        if (loan.isOverdue(today)) {
            throw new InvalidOperationException("Loan " + loan.getId() + " is overdue (it was due " + loan.getDueDate()
                    + "). An overdue book must be returned, not renewed.");
        }
        if (loan.getRenewals() >= patron.getMaxRenewals()) {
            throw new LimitExceededException("Loan " + loan.getId() + " was already renewed "
                    + Text.plural(loan.getRenewals(), "time", "times") + ", the most allowed for "
                    + patron.getMembershipType().label() + " members");
        }
        if (holds.hasWaitingReservations(loan.getIsbn())) {
            throw new InvalidOperationException(Text.quote(loan.getBookTitle())
                    + " cannot be renewed because other patrons are waiting for it");
        }
        LocalDate previousDue = loan.getDueDate();
        loan.renew(previousDue.plusDays(patron.getLoanPeriodDays()));
        events.publish(LibraryEventType.LOAN_RENEWED, "Renewed " + loan.getId() + " " + Text.quote(loan.getBookTitle())
                + " for " + patron.getName() + ": due " + previousDue + " -> " + loan.getDueDate()
                + " (renewal " + loan.getRenewals() + " of " + patron.getMaxRenewals() + ")", patron.getId(), loan.getIsbn());
        return loan;
    }

    /**
     * Sends one overdue notice per loan, the first time the loan is found overdue. Called every
     * library day by {@link CalendarService}. Returns how many notices were sent.
     */
    public int sendOverdueNotices() {
        LocalDate today = clock.today();
        int sent = 0;
        for (Loan loan : loans.findAll(l -> l.isOverdue(today) && !l.isOverdueNoticeSent())) {
            Patron patron = patrons.getRequired(loan.getPatronId(), "Patron");
            loan.markOverdueNoticeSent();
            long days = loan.daysOverdue(today);
            String feeSoFar = Text.money(patron.calculateLateFee(days));
            events.publish(LibraryEventType.LOAN_OVERDUE, Text.quote(loan.getBookTitle()) + " (copy " + loan.getCopyId()
                            + ") borrowed by " + patron.getName() + " was due " + loan.getDueDate() + " and is "
                            + Text.plural(days, "day", "days") + " overdue",
                    patron.getId(), loan.getIsbn(),
                    Text.quote(loan.getBookTitle()) + " was due on " + loan.getDueDate() + " and is now overdue."
                            + " Late fee so far: " + feeSoFar + ". Please return it soon.");
            sent++;
        }
        return sent;
    }

    public Optional<Loan> findActiveLoanForCopy(String copyId) {
        return loans.findAll(loan -> loan.isActive() && loan.getCopyId().equalsIgnoreCase(copyId.trim()))
                .stream().findFirst();
    }

    public Loan getLoan(String loanId) {
        return loans.getRequired(loanId, "Loan");
    }

    /** Loans not yet returned, earliest due date first. */
    public List<Loan> activeLoans() {
        return loans.findAll(Loan::isActive).stream()
                .sorted(Comparator.comparing(Loan::getDueDate).thenComparing(Loan::getId))
                .toList();
    }

    public List<Loan> overdueLoans() {
        LocalDate today = clock.today();
        return activeLoans().stream().filter(loan -> loan.isOverdue(today)).toList();
    }

    public List<Loan> activeLoansOf(String patronId) {
        return loans.findAll(loan -> loan.isActive() && loan.getPatronId().equals(patronId));
    }

    private Book findBook(String isbn) {
        String key = Isbn.normalize(isbn).orElseThrow(() ->
                new ValidationException("isbn", "must be a valid ISBN-10 or ISBN-13 (the check digit is verified)"));
        return books.getRequired(key, "Book with ISBN");
    }

    /** Builds a message that says why no copy can be lent here, and what the patron can do instead. */
    private NotAvailableException notAvailable(Book book, Branch branch, List<BookCopy> here) {
        List<BookCopy> all = copies.findAll(c -> c.getIsbn().equals(book.getIsbn()));
        if (all.isEmpty()) {
            return new NotAvailableException("The library has no copies of " + Text.quote(book.getTitle()));
        }
        StringBuilder message = new StringBuilder("No copy of " + Text.quote(book.getTitle())
                + " is available at " + branch.getName());
        long heldForOthers = here.stream().filter(c -> c.getStatus() == CopyStatus.ON_HOLD).count();
        if (heldForOthers > 0) {
            message.append(" (").append(Text.plural(heldForOthers, "copy is", "copies are"))
                    .append(" held for other patrons' reservations)");
        }
        Map<String, Long> availableElsewhere = all.stream()
                .filter(BookCopy::isAvailable)
                .collect(Collectors.groupingBy(BookCopy::getBranchId, TreeMap::new, Collectors.counting()));
        if (!availableElsewhere.isEmpty()) {
            message.append(". Available at: ").append(availableElsewhere.entrySet().stream()
                            .map(e -> branches.findById(e.getKey()).map(Branch::getName).orElse(e.getKey()) + " (" + e.getValue() + ")")
                            .collect(Collectors.joining(", ")))
                    .append(". Borrow it there, or transfer a copy to ").append(branch.getName()).append(".");
        } else {
            message.append(". Every copy is borrowed, on hold or in transit: reserve it to join the queue.");
        }
        return new NotAvailableException(message.toString());
    }
}

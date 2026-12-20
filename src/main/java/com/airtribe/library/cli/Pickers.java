package com.airtribe.library.cli;

import com.airtribe.library.exception.InvalidOperationException;
import com.airtribe.library.exception.NotFoundException;
import com.airtribe.library.model.Book;
import com.airtribe.library.model.Branch;
import com.airtribe.library.model.Loan;
import com.airtribe.library.model.Patron;
import com.airtribe.library.search.SearchField;
import com.airtribe.library.service.BranchService;
import com.airtribe.library.service.CatalogService;
import com.airtribe.library.service.LendingService;
import com.airtribe.library.service.PatronService;
import com.airtribe.library.util.Isbn;
import com.airtribe.library.util.Text;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Questions that pick an existing book, patron, branch or loan. Each one accepts an ID, or
 * search words, or just Enter to choose from a numbered list, so nobody has to remember IDs.
 */
final class Pickers {

    private final ConsoleIO io;
    private final CatalogService catalog;
    private final PatronService patrons;
    private final BranchService branches;
    private final LendingService lending;
    private final LibrarySession session;

    Pickers(ConsoleIO io, CatalogService catalog, PatronService patrons, BranchService branches,
            LendingService lending, LibrarySession session) {
        this.io = Objects.requireNonNull(io);
        this.catalog = Objects.requireNonNull(catalog);
        this.patrons = Objects.requireNonNull(patrons);
        this.branches = Objects.requireNonNull(branches);
        this.lending = Objects.requireNonNull(lending);
        this.session = Objects.requireNonNull(session);
    }

    Book book(String question) {
        while (true) {
            String answer = io.readLine(question + " (ISBN or words from the title or author; press Enter to list all): ");
            if (answer.isEmpty()) {
                List<Book> all = catalog.listBooks();
                if (all.isEmpty()) {
                    throw new InvalidOperationException("The catalogue is empty. Add a book first.");
                }
                return io.choose("Books:", all, Formats::book, null);
            }
            Optional<Book> byIsbn = catalog.findBook(answer);
            if (byIsbn.isPresent()) {
                return selected(byIsbn.get());
            }
            if (Isbn.isValid(answer)) {
                throw new NotFoundException("Book with ISBN", Isbn.normalize(answer).orElseThrow());
            }
            List<Book> hits = catalog.search(SearchField.ANY, answer);
            if (hits.size() == 1) {
                return selected(hits.get(0));
            }
            if (hits.size() > 1) {
                return io.choose("Matching books:", hits, Formats::book, null);
            }
            io.println("  No book matches '" + answer + "'. Try again, or press Enter to see every book.");
        }
    }

    Patron patron(String question) {
        String answer = io.readLine(question + " (patron ID or name; press Enter to choose from the list): ");
        List<Patron> all = patrons.list();
        if (all.isEmpty()) {
            throw new InvalidOperationException("There are no patrons yet. Register one first.");
        }
        if (answer.isEmpty()) {
            return io.choose("Patrons:", all, Formats::patron, null);
        }
        Optional<Patron> byId = all.stream().filter(p -> p.getId().equalsIgnoreCase(answer)).findFirst();
        if (byId.isPresent()) {
            return byId.get();
        }
        String wanted = answer.toLowerCase(Locale.ROOT);
        List<Patron> byName = all.stream().filter(p -> p.getName().toLowerCase(Locale.ROOT).contains(wanted)).toList();
        if (byName.size() == 1) {
            io.println("  Selected: " + Formats.patron(byName.get(0)));
            return byName.get(0);
        }
        if (byName.size() > 1) {
            return io.choose("Matching patrons:", byName, Formats::patron, null);
        }
        throw new NotFoundException("Patron", answer);
    }

    Branch branch(String question, Branch defaultBranch) {
        List<Branch> all = branches.list();
        if (all.isEmpty()) {
            throw new InvalidOperationException("There is no branch yet. Add one under 'Inventory and branches' first.");
        }
        return io.choose(question + ":", all, Branch::toString, defaultBranch);
    }

    /** The copy ID of an active loan: typed in, or chosen from the list of active loans. */
    String loanedCopyId(String question) {
        String answer = io.readLine(question + " (copy ID; press Enter to choose from the active loans): ");
        if (!answer.isEmpty()) {
            return answer;
        }
        return activeLoan().getCopyId();
    }

    /** An active loan: by loan ID, by copy ID, or chosen from the list. */
    Loan loan(String question) {
        String answer = io.readLine(question + " (loan ID or copy ID; press Enter to choose from the active loans): ");
        if (answer.isEmpty()) {
            return activeLoan();
        }
        return lending.findActiveLoanForCopy(answer).orElseGet(() -> lending.getLoan(answer));
    }

    String patronName(String patronId) {
        try {
            return patrons.get(patronId).getName();
        } catch (NotFoundException e) {
            return patronId;
        }
    }

    String branchName(String branchId) {
        return branches.find(branchId).map(Branch::getName).orElse(branchId);
    }

    private Loan activeLoan() {
        List<Loan> active = lending.activeLoans();
        if (active.isEmpty()) {
            throw new InvalidOperationException("No books are out on loan.");
        }
        return io.choose("Active loans:", active, loan -> loan.getCopyId() + "  " + Text.quote(loan.getBookTitle())
                + " - " + patronName(loan.getPatronId()) + ", due " + loan.getDueDate()
                + (loan.isOverdue(session.today()) ? " (OVERDUE)" : "") + " [" + loan.getId() + "]", null);
    }

    private Book selected(Book book) {
        io.println("  Selected: " + Formats.book(book));
        return book;
    }
}

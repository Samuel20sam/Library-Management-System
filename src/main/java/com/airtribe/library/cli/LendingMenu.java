package com.airtribe.library.cli;

import com.airtribe.library.model.Book;
import com.airtribe.library.model.Branch;
import com.airtribe.library.model.Loan;
import com.airtribe.library.model.Patron;
import com.airtribe.library.service.LendingService;
import com.airtribe.library.service.PatronService;
import com.airtribe.library.service.ReturnReceipt;
import com.airtribe.library.util.Text;

import java.time.LocalDate;
import java.util.List;

/** The lending process: checkout, return, renewal, and the lists of active and overdue loans. */
final class LendingMenu extends BaseSection {

    private final LendingService lending;
    private final PatronService patrons;

    LendingMenu(ConsoleIO io, Pickers pick, LibrarySession session, LendingService lending, PatronService patrons) {
        super(io, pick, session);
        this.lending = lending;
        this.patrons = patrons;
        add("Check out a book", this::checkout);
        add("Return a book", this::returnBook);
        add("Renew a loan", this::renew);
        add("List active loans", this::listActive);
        add("List overdue loans", this::listOverdue);
    }

    @Override
    public String title() {
        return "Lending (check out, return, renew)";
    }

    private void checkout() {
        Branch branch = session.workingBranch();
        io.println("Branch: " + branch.getName() + " (the working branch)");
        Patron patron = pick.patron("Patron");
        Book book = pick.book("Book");
        Loan loan = lending.checkout(patron.getId(), book.getIsbn(), branch.getId());
        io.println("Checked out " + Text.quote(book.getTitle()) + " (copy " + loan.getCopyId() + ") to " + patron.getName()
                + ". Due back " + loan.getDueDate() + ". Loan " + loan.getId() + ".");
    }

    private void returnBook() {
        Branch branch = session.workingBranch();
        io.println("Branch: " + branch.getName() + " (the working branch)");
        String copyId = pick.loanedCopyId("Copy being returned");
        ReturnReceipt receipt = lending.returnBook(copyId, branch.getId());
        Loan loan = receipt.loan();
        io.println("Returned " + Text.quote(loan.getBookTitle()) + " (copy " + loan.getCopyId() + ") from "
                + pick.patronName(loan.getPatronId()) + ": "
                + (receipt.wasLate() ? Text.plural(receipt.daysLate(), "day", "days") + " late, late fee "
                + Text.money(receipt.lateFee()) + "." : "on time, no fee."));
        receipt.hold().ifPresent(r -> io.println("This copy is now on hold for " + pick.patronName(r.getPatronId())
                + " (reservation " + r.getId() + ") until " + r.getHoldExpiresOn() + ". Put it on the holds shelf."));
    }

    private void renew() {
        Loan loan = pick.loan("Loan to renew");
        LocalDate before = loan.getDueDate();
        Loan renewed = lending.renew(loan.getId());
        io.println("Renewed " + renewed.getId() + " " + Text.quote(renewed.getBookTitle()) + ": due " + before + " -> "
                + renewed.getDueDate() + " (renewal " + renewed.getRenewals() + " of "
                + patrons.get(renewed.getPatronId()).getMaxRenewals() + ").");
    }

    private void listActive() {
        LocalDate today = session.today();
        List<Loan> active = lending.activeLoans();
        table(List.of("Loan", "Copy", "Title", "Patron", "Branch", "Borrowed", "Due", "Status"),
                active.stream().map(loan -> List.of(loan.getId(), loan.getCopyId(), loan.getBookTitle(),
                        pick.patronName(loan.getPatronId()), pick.branchName(loan.getBranchId()),
                        loan.getCheckoutDate().toString(), loan.getDueDate().toString(),
                        loan.statusOn(today).label())).toList());
        io.println("  " + Text.plural(active.size(), "active loan", "active loans") + ", earliest due first");
    }

    private void listOverdue() {
        LocalDate today = session.today();
        List<Loan> overdue = lending.overdueLoans();
        table(List.of("Loan", "Copy", "Title", "Patron", "Due", "Days overdue", "Fee so far"),
                overdue.stream().map(loan -> {
                    long days = loan.daysOverdue(today);
                    return List.of(loan.getId(), loan.getCopyId(), loan.getBookTitle(), pick.patronName(loan.getPatronId()),
                            loan.getDueDate().toString(), String.valueOf(days),
                            Text.money(patrons.get(loan.getPatronId()).calculateLateFee(days)));
                }).toList());
        io.println("  " + Text.plural(overdue.size(), "overdue loan", "overdue loans") + " on " + today);
    }
}

package com.airtribe.library.cli;

import com.airtribe.library.exception.InvalidOperationException;
import com.airtribe.library.model.Book;
import com.airtribe.library.model.BookCopy;
import com.airtribe.library.model.Branch;
import com.airtribe.library.model.Loan;
import com.airtribe.library.model.Transfer;
import com.airtribe.library.service.BranchService;
import com.airtribe.library.service.CatalogService;
import com.airtribe.library.service.InventoryService;
import com.airtribe.library.service.InventoryService.BookAvailability;
import com.airtribe.library.service.InventoryService.Summary;
import com.airtribe.library.service.LendingService;
import com.airtribe.library.util.Text;

import java.time.LocalDate;
import java.util.List;

/** Inventory (available and borrowed books) and multi-branch support (branches and transfers). */
final class InventoryMenu extends BaseSection {

    private final InventoryService inventory;
    private final BranchService branches;
    private final CatalogService catalog;
    private final LendingService lending;

    InventoryMenu(ConsoleIO io, Pickers pick, LibrarySession session, InventoryService inventory,
                  BranchService branches, CatalogService catalog, LendingService lending) {
        super(io, pick, session);
        this.inventory = inventory;
        this.branches = branches;
        this.catalog = catalog;
        this.lending = lending;
        add("Inventory summary by branch", this::summary);
        add("Available books", this::availableBooks);
        add("Borrowed books", this::borrowedBooks);
        add("List branches", this::listBranches);
        add("Add a branch", this::addBranch);
        add("Switch the working branch", this::switchBranch);
        add("Transfer a copy to another branch", this::transfer);
        add("Receive a transfer", this::receive);
        add("List transfers", this::listTransfers);
    }

    @Override
    public String title() {
        return "Inventory and branches";
    }

    private void summary() {
        List<Summary> summaries = inventory.summaryByBranch();
        table(List.of("Branch", "Titles", "Copies", "Available", "Borrowed", "On hold", "In transit"),
                summaries.stream().map(s -> List.of(s.scope(), String.valueOf(s.titles()), String.valueOf(s.copies().total()),
                        String.valueOf(s.copies().available()), String.valueOf(s.copies().borrowed()),
                        String.valueOf(s.copies().onHold()), String.valueOf(s.copies().inTransit()))).toList());
        io.println("  A copy in transit is counted at the branch that sent it until it is received.");
    }

    private void availableBooks() {
        boolean onlyHere = io.confirm("Only at the working branch, " + session.workingBranch().getName() + "?");
        String branchId = onlyHere ? session.workingBranch().getId() : null;
        List<BookAvailability> available = inventory.availableBooks(branchId);
        table(List.of("ISBN", "Title", "Author", "On shelf", "Copies"),
                available.stream().map(a -> List.of(a.book().getIsbn(), a.book().getTitle(), a.book().getAuthor(),
                        String.valueOf(a.copies().available()), String.valueOf(a.copies().total()))).toList());
        io.println("  " + Text.plural(available.size(), "title", "titles") + " with a copy on the shelf"
                + (onlyHere ? " at " + session.workingBranch().getName() : ""));
    }

    private void borrowedBooks() {
        LocalDate today = session.today();
        List<Loan> active = lending.activeLoans();
        table(List.of("Title", "Copy", "Borrowed by", "From branch", "Due", "Status"),
                active.stream().map(loan -> List.of(loan.getBookTitle(), loan.getCopyId(), pick.patronName(loan.getPatronId()),
                        pick.branchName(loan.getBranchId()), loan.getDueDate().toString(),
                        loan.statusOn(today).label())).toList());
        io.println("  " + Text.plural(active.size(), "copy", "copies") + " out on loan");
    }

    private void listBranches() {
        List<Branch> all = branches.list();
        table(List.of("ID", "Name", "Address", "Copies", "Available", "Borrowed", "Working"),
                all.stream().map(branch -> {
                    Summary s = inventory.summary(branch.getId());
                    boolean working = session.workingBranchIfAny().map(branch::equals).orElse(false);
                    return List.of(branch.getId(), branch.getName(), branch.getAddress(),
                            String.valueOf(s.copies().total()), String.valueOf(s.copies().available()),
                            String.valueOf(s.copies().borrowed()), working ? "yes" : "");
                }).toList());
    }

    private void addBranch() {
        String name = io.readLine("Branch name: ");
        String address = io.readLine("Address: ");
        Branch branch = branches.addBranch(name, address);
        io.println("Added branch " + branch + ".");
        io.println("Working branch: " + session.workingBranchLabel());
    }

    private void switchBranch() {
        Branch branch = pick.branch("Work at which branch", session.workingBranch());
        session.switchTo(branch);
        io.println("Working branch is now " + branch + ". Checkouts and returns happen here.");
    }

    private void transfer() {
        Book book = pick.book("Book to transfer");
        List<BookCopy> copies = catalog.copiesOf(book.getIsbn());
        if (copies.isEmpty()) {
            throw new InvalidOperationException("The library has no copies of " + Text.quote(book.getTitle()));
        }
        table(List.of("Copy", "Branch", "Status"), copies.stream()
                .map(c -> List.of(c.getId(), pick.branchName(c.getBranchId()), c.getStatus().label())).toList());
        BookCopy copy = io.choose("Copy to send (only an available copy can travel):", copies,
                c -> c.getId() + " at " + pick.branchName(c.getBranchId()) + " (" + c.getStatus().label() + ")", null);
        List<Branch> destinations = branches.list().stream().filter(b -> !b.getId().equals(copy.getBranchId())).toList();
        if (destinations.isEmpty()) {
            throw new InvalidOperationException("There is no other branch to send it to. Add a branch first.");
        }
        Branch to = io.choose("Send it to:", destinations, Branch::toString, null);
        Transfer transfer = branches.transferCopy(copy.getId(), to.getId());
        io.println("Sent copy " + copy.getId() + " to " + to.getName() + " (transfer " + transfer.getId()
                + "). When it arrives, use 'Receive a transfer'.");
    }

    private void receive() {
        List<Transfer> inTransit = branches.inTransit();
        if (inTransit.isEmpty()) {
            io.println("No copies are in transit.");
            return;
        }
        Transfer transfer = io.choose("Copies in transit:", inTransit, t -> t.getId() + "  " + Text.quote(t.getBookTitle())
                + " (copy " + t.getCopyId() + ") " + pick.branchName(t.getFromBranchId()) + " -> "
                + pick.branchName(t.getToBranchId()) + ", sent " + t.getSentOn(), null);
        Transfer received = branches.receiveTransfer(transfer.getId());
        io.println("Received " + received.getId() + ": copy " + received.getCopyId() + " is now at "
                + pick.branchName(received.getToBranchId()) + ".");
    }

    private void listTransfers() {
        List<Transfer> all = branches.transfers();
        table(List.of("Transfer", "Title", "Copy", "From", "To", "Sent", "Received", "Status"),
                all.stream().map(t -> List.of(t.getId(), t.getBookTitle(), t.getCopyId(), pick.branchName(t.getFromBranchId()),
                        pick.branchName(t.getToBranchId()), t.getSentOn().toString(),
                        t.getReceivedOn() == null ? "-" : t.getReceivedOn().toString(), t.getStatus().label())).toList());
    }
}

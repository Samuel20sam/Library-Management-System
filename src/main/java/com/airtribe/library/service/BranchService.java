package com.airtribe.library.service;

import com.airtribe.library.event.EventPublisher;
import com.airtribe.library.event.LibraryEventType;
import com.airtribe.library.exception.DuplicateException;
import com.airtribe.library.exception.InvalidOperationException;
import com.airtribe.library.model.Book;
import com.airtribe.library.model.BookCopy;
import com.airtribe.library.model.Branch;
import com.airtribe.library.model.Transfer;
import com.airtribe.library.model.TransferStatus;
import com.airtribe.library.repository.Repository;
import com.airtribe.library.util.IdGenerator;
import com.airtribe.library.util.LibraryClock;
import com.airtribe.library.util.Text;
import com.airtribe.library.util.Validator;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Multi-branch support: branches, and moving copies between them. A transfer has two steps:
 * {@link #transferCopy} sends the copy (it is IN_TRANSIT and cannot be lent), and
 * {@link #receiveTransfer} records its arrival, when it is offered to the reservation queue there.
 */
public class BranchService {

    private final Repository<Branch> branches;
    private final Repository<BookCopy> copies;
    private final Repository<Book> books;
    private final Repository<Transfer> transfers;
    private final HoldManager holds;
    private final IdGenerator branchIds;
    private final IdGenerator transferIds;
    private final EventPublisher events;
    private final LibraryClock clock;

    public BranchService(Repository<Branch> branches, Repository<BookCopy> copies, Repository<Book> books,
                         Repository<Transfer> transfers, HoldManager holds, IdGenerator branchIds,
                         IdGenerator transferIds, EventPublisher events, LibraryClock clock) {
        this.branches = Objects.requireNonNull(branches);
        this.copies = Objects.requireNonNull(copies);
        this.books = Objects.requireNonNull(books);
        this.transfers = Objects.requireNonNull(transfers);
        this.holds = Objects.requireNonNull(holds);
        this.branchIds = Objects.requireNonNull(branchIds);
        this.transferIds = Objects.requireNonNull(transferIds);
        this.events = Objects.requireNonNull(events);
        this.clock = Objects.requireNonNull(clock);
    }

    public Branch addBranch(String name, String address) {
        new Validator().notBlank("name", name, Branch.MAX_NAME_LENGTH)
                .notBlank("address", address, Branch.MAX_ADDRESS_LENGTH)
                .throwIfInvalid();
        branches.findAll(b -> b.getName().equalsIgnoreCase(name.trim())).stream().findFirst().ifPresent(existing -> {
            throw new DuplicateException("A branch called " + existing.getName() + " already exists (" + existing.getId() + ")");
        });
        Branch branch = branches.save(new Branch(branchIds.next(), name.trim(), address.trim()));
        events.publish(LibraryEventType.BRANCH_ADDED, "Opened branch " + branch + ", " + branch.getAddress());
        return branch;
    }

    public Branch get(String branchId) {
        return branches.getRequired(branchId, "Branch");
    }

    public Optional<Branch> find(String branchId) {
        return branches.findById(branchId);
    }

    public List<Branch> list() {
        return branches.findAll();
    }

    /** Step 1: sends an available copy to another branch. */
    public Transfer transferCopy(String copyId, String toBranchId) {
        BookCopy copy = copies.getRequired(copyId, "Copy");
        Branch to = get(toBranchId);
        Branch from = get(copy.getBranchId());
        if (from.equals(to)) {
            throw new InvalidOperationException("Copy " + copy.getId() + " is already at " + to.getName());
        }
        Book book = books.getRequired(copy.getIsbn(), "Book with ISBN");
        copy.sendInTransit();
        Transfer transfer = transfers.save(new Transfer(transferIds.next(), copy.getId(), book.getIsbn(), book.getTitle(),
                from.getId(), to.getId(), clock.today()));
        events.publish(LibraryEventType.TRANSFER_STARTED, transfer.getId() + ": " + Text.quote(book.getTitle())
                + " (copy " + copy.getId() + ") sent from " + from.getName() + " to " + to.getName(), null, book.getIsbn());
        return transfer;
    }

    /** Step 2: the copy has arrived. It becomes available there, or is held for a waiting patron. */
    public Transfer receiveTransfer(String transferId) {
        Transfer transfer = transfers.getRequired(transferId, "Transfer");
        if (transfer.getStatus() != TransferStatus.IN_TRANSIT) {
            throw new InvalidOperationException("Transfer " + transfer.getId() + " was already received on "
                    + transfer.getReceivedOn());
        }
        BookCopy copy = copies.getRequired(transfer.getCopyId(), "Copy");
        Branch to = get(transfer.getToBranchId());
        copy.receiveAt(to.getId());
        transfer.receive(clock.today());
        events.publish(LibraryEventType.TRANSFER_RECEIVED, transfer.getId() + ": " + Text.quote(transfer.getBookTitle())
                + " (copy " + copy.getId() + ") arrived at " + to.getName(), null, transfer.getIsbn());
        holds.offerCopy(copy);
        return transfer;
    }

    /** Every transfer, oldest first. */
    public List<Transfer> transfers() {
        return transfers.findAll();
    }

    public List<Transfer> inTransit() {
        return transfers.findAll(t -> t.getStatus() == TransferStatus.IN_TRANSIT);
    }
}

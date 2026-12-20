package com.airtribe.library.model;

import com.airtribe.library.exception.InvalidOperationException;

import java.time.LocalDate;
import java.util.Objects;

/** A copy moving from one branch to another. It is sent first and received later, in two steps. */
public final class Transfer implements Identifiable {

    private final String id;
    private final String copyId;
    private final String isbn;
    private final String bookTitle;
    private final String fromBranchId;
    private final String toBranchId;
    private final LocalDate sentOn;
    private TransferStatus status = TransferStatus.IN_TRANSIT;
    private LocalDate receivedOn;

    public Transfer(String id, String copyId, String isbn, String bookTitle, String fromBranchId,
                    String toBranchId, LocalDate sentOn) {
        this.id = Objects.requireNonNull(id, "id");
        this.copyId = Objects.requireNonNull(copyId, "copyId");
        this.isbn = Objects.requireNonNull(isbn, "isbn");
        this.bookTitle = Objects.requireNonNull(bookTitle, "bookTitle");
        this.fromBranchId = Objects.requireNonNull(fromBranchId, "fromBranchId");
        this.toBranchId = Objects.requireNonNull(toBranchId, "toBranchId");
        this.sentOn = Objects.requireNonNull(sentOn, "sentOn");
    }

    public void receive(LocalDate today) {
        if (status != TransferStatus.IN_TRANSIT) {
            throw new InvalidOperationException("Transfer " + id + " was already received on " + receivedOn);
        }
        status = TransferStatus.RECEIVED;
        receivedOn = today;
    }

    @Override
    public String getId() {
        return id;
    }

    public String getCopyId() {
        return copyId;
    }

    public String getIsbn() {
        return isbn;
    }

    public String getBookTitle() {
        return bookTitle;
    }

    public String getFromBranchId() {
        return fromBranchId;
    }

    public String getToBranchId() {
        return toBranchId;
    }

    public LocalDate getSentOn() {
        return sentOn;
    }

    public TransferStatus getStatus() {
        return status;
    }

    public LocalDate getReceivedOn() {
        return receivedOn;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Transfer transfer && id.equals(transfer.id));
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return id + " copy " + copyId + " " + fromBranchId + " -> " + toBranchId + " (" + status.label() + ")";
    }
}

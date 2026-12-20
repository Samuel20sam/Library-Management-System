package com.airtribe.library.model;

import com.airtribe.library.exception.InvalidOperationException;

import java.time.LocalDate;
import java.util.Objects;

/**
 * One physical copy of a {@link Book}, kept at one branch. Its status only changes through the
 * methods below, and each method checks that the change is allowed from the current status
 * (a small state machine), so a borrowed copy can never be sent to another branch, for example.
 *
 * <pre>
 *   AVAILABLE --markBorrowed--> BORROWED --markReturned--> AVAILABLE
 *   AVAILABLE --placeOnHold---> ON_HOLD  --markBorrowed--> BORROWED   (by the patron it is held for)
 *                               ON_HOLD  --releaseHold---> AVAILABLE
 *   AVAILABLE --sendInTransit-> IN_TRANSIT --receiveAt---> AVAILABLE  (at the new branch)
 * </pre>
 */
public final class BookCopy implements Identifiable {

    private final String id;
    private final String isbn;
    private final LocalDate addedOn;
    private String branchId;
    private CopyStatus status = CopyStatus.AVAILABLE;
    private String heldForPatronId;

    public BookCopy(String id, String isbn, String branchId, LocalDate addedOn) {
        this.id = Objects.requireNonNull(id, "id");
        this.isbn = Objects.requireNonNull(isbn, "isbn");
        this.branchId = Objects.requireNonNull(branchId, "branchId");
        this.addedOn = Objects.requireNonNull(addedOn, "addedOn");
    }

    @Override
    public String getId() {
        return id;
    }

    public String getIsbn() {
        return isbn;
    }

    public String getBranchId() {
        return branchId;
    }

    public LocalDate getAddedOn() {
        return addedOn;
    }

    public CopyStatus getStatus() {
        return status;
    }

    /** The patron this copy is kept for while it is {@link CopyStatus#ON_HOLD}, otherwise null. */
    public String getHeldForPatronId() {
        return heldForPatronId;
    }

    public boolean isAvailable() {
        return status == CopyStatus.AVAILABLE;
    }

    public boolean isHeldFor(String patronId) {
        return status == CopyStatus.ON_HOLD && Objects.equals(heldForPatronId, patronId);
    }

    /** Checkout. Allowed from AVAILABLE, or from ON_HOLD (the service checks who it is held for). */
    public void markBorrowed() {
        if (status != CopyStatus.AVAILABLE && status != CopyStatus.ON_HOLD) {
            throw refused("borrowed");
        }
        status = CopyStatus.BORROWED;
        heldForPatronId = null;
    }

    /** Return. The copy stays at the branch where it was returned ("floating" collection). */
    public void markReturned(String returnBranchId) {
        require(CopyStatus.BORROWED, "returned");
        this.branchId = Objects.requireNonNull(returnBranchId, "returnBranchId");
        status = CopyStatus.AVAILABLE;
    }

    public void placeOnHold(String patronId) {
        require(CopyStatus.AVAILABLE, "placed on hold");
        status = CopyStatus.ON_HOLD;
        heldForPatronId = Objects.requireNonNull(patronId, "patronId");
    }

    public void releaseHold() {
        require(CopyStatus.ON_HOLD, "released from hold");
        status = CopyStatus.AVAILABLE;
        heldForPatronId = null;
    }

    public void sendInTransit() {
        require(CopyStatus.AVAILABLE, "sent to another branch");
        status = CopyStatus.IN_TRANSIT;
    }

    public void receiveAt(String newBranchId) {
        require(CopyStatus.IN_TRANSIT, "received at a branch");
        this.branchId = Objects.requireNonNull(newBranchId, "newBranchId");
        status = CopyStatus.AVAILABLE;
    }

    private void require(CopyStatus expected, String action) {
        if (status != expected) {
            throw refused(action);
        }
    }

    private InvalidOperationException refused(String action) {
        return new InvalidOperationException("Copy " + id + " is " + status.label() + ", so it cannot be " + action);
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof BookCopy copy && id.equals(copy.id));
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return id + " (" + status.label() + " at " + branchId + ")";
    }
}

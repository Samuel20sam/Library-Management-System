package com.airtribe.library.model;

import com.airtribe.library.exception.InvalidOperationException;

import java.time.LocalDate;
import java.util.Objects;

/**
 * A patron's place in the queue for a book, to be picked up at one branch.
 *
 * <pre>
 *   WAITING --markReady--> READY --fulfil--> FULFILLED
 *   WAITING --fulfil-----> FULFILLED   (the patron borrowed another copy)
 *   WAITING or READY --cancel--> CANCELLED
 *   READY --expire--> EXPIRED          (not collected in time)
 * </pre>
 */
public final class Reservation implements Identifiable {

    private final String id;
    private final String isbn;
    private final String bookTitle;
    private final String patronId;
    private final String pickupBranchId;
    private final LocalDate reservedOn;
    private ReservationStatus status = ReservationStatus.WAITING;
    private String heldCopyId;
    private LocalDate readyOn;
    private LocalDate holdExpiresOn;
    private LocalDate closedOn;

    public Reservation(String id, String isbn, String bookTitle, String patronId, String pickupBranchId,
                       LocalDate reservedOn) {
        this.id = Objects.requireNonNull(id, "id");
        this.isbn = Objects.requireNonNull(isbn, "isbn");
        this.bookTitle = Objects.requireNonNull(bookTitle, "bookTitle");
        this.patronId = Objects.requireNonNull(patronId, "patronId");
        this.pickupBranchId = Objects.requireNonNull(pickupBranchId, "pickupBranchId");
        this.reservedOn = Objects.requireNonNull(reservedOn, "reservedOn");
    }

    public boolean isActive() {
        return status.isActive();
    }

    /** A copy has been put aside; the patron can collect it until {@code expiresOn}, inclusive. */
    public void markReady(String copyId, LocalDate today, LocalDate expiresOn) {
        require(status == ReservationStatus.WAITING, "marked ready");
        this.heldCopyId = Objects.requireNonNull(copyId, "copyId");
        this.readyOn = today;
        this.holdExpiresOn = expiresOn;
        this.status = ReservationStatus.READY;
    }

    public void fulfil(LocalDate today) {
        require(isActive(), "fulfilled");
        close(ReservationStatus.FULFILLED, today);
    }

    public void cancel(LocalDate today) {
        require(isActive(), "cancelled");
        close(ReservationStatus.CANCELLED, today);
    }

    public void expire(LocalDate today) {
        require(status == ReservationStatus.READY, "expired");
        close(ReservationStatus.EXPIRED, today);
    }

    public boolean isHoldExpired(LocalDate today) {
        return status == ReservationStatus.READY && today.isAfter(holdExpiresOn);
    }

    private void close(ReservationStatus finalStatus, LocalDate today) {
        this.status = finalStatus;
        this.closedOn = today;
    }

    private void require(boolean allowed, String action) {
        if (!allowed) {
            throw new InvalidOperationException("Reservation " + id + " is " + status.label().toLowerCase()
                    + ", so it cannot be " + action);
        }
    }

    @Override
    public String getId() {
        return id;
    }

    public String getIsbn() {
        return isbn;
    }

    public String getBookTitle() {
        return bookTitle;
    }

    public String getPatronId() {
        return patronId;
    }

    public String getPickupBranchId() {
        return pickupBranchId;
    }

    public LocalDate getReservedOn() {
        return reservedOn;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    /** The copy kept aside while READY (also kept afterwards for the record), otherwise null. */
    public String getHeldCopyId() {
        return heldCopyId;
    }

    public LocalDate getReadyOn() {
        return readyOn;
    }

    public LocalDate getHoldExpiresOn() {
        return holdExpiresOn;
    }

    public LocalDate getClosedOn() {
        return closedOn;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Reservation reservation && id.equals(reservation.id));
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return id + " '" + bookTitle + "' for " + patronId + " (" + status.label() + ")";
    }
}

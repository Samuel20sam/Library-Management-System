package com.airtribe.library.model;

import com.airtribe.library.exception.InvalidOperationException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * One checkout of one copy by one patron. Loans are never deleted: a returned loan stays as
 * the patron's borrowing history. The book title is copied in at checkout, so the history
 * still reads well if the book is later removed from the catalogue.
 */
public final class Loan implements Identifiable {

    private final String id;
    private final String copyId;
    private final String isbn;
    private final String bookTitle;
    private final String patronId;
    private final String branchId;
    private final LocalDate checkoutDate;
    private LocalDate dueDate;
    private LocalDate returnDate;
    private String returnBranchId;
    private int renewals;
    private BigDecimal lateFee = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private boolean overdueNoticeSent;

    public Loan(String id, String copyId, String isbn, String bookTitle, String patronId, String branchId,
                LocalDate checkoutDate, LocalDate dueDate) {
        this.id = Objects.requireNonNull(id, "id");
        this.copyId = Objects.requireNonNull(copyId, "copyId");
        this.isbn = Objects.requireNonNull(isbn, "isbn");
        this.bookTitle = Objects.requireNonNull(bookTitle, "bookTitle");
        this.patronId = Objects.requireNonNull(patronId, "patronId");
        this.branchId = Objects.requireNonNull(branchId, "branchId");
        this.checkoutDate = Objects.requireNonNull(checkoutDate, "checkoutDate");
        this.dueDate = Objects.requireNonNull(dueDate, "dueDate");
        if (dueDate.isBefore(checkoutDate)) {
            throw new IllegalArgumentException("dueDate must not be before checkoutDate");
        }
    }

    public boolean isActive() {
        return returnDate == null;
    }

    public boolean isOverdue(LocalDate today) {
        return isActive() && today.isAfter(dueDate);
    }

    /** Days past the due date: up to today for an active loan, up to the return date for a returned one. */
    public long daysOverdue(LocalDate today) {
        LocalDate end = isActive() ? today : returnDate;
        return Math.max(0, ChronoUnit.DAYS.between(dueDate, end));
    }

    public boolean wasReturnedLate() {
        return !isActive() && returnDate.isAfter(dueDate);
    }

    public LoanStatus statusOn(LocalDate today) {
        if (!isActive()) {
            return LoanStatus.RETURNED;
        }
        return isOverdue(today) ? LoanStatus.OVERDUE : LoanStatus.ACTIVE;
    }

    public void renew(LocalDate newDueDate) {
        requireActive("renewed");
        if (!newDueDate.isAfter(dueDate)) {
            throw new IllegalArgumentException("a renewal must move the due date forward");
        }
        renewals++;
        dueDate = newDueDate;
    }

    public void close(LocalDate returnedOn, String returnedAtBranchId, BigDecimal fee) {
        requireActive("returned");
        this.returnDate = Objects.requireNonNull(returnedOn, "returnedOn");
        this.returnBranchId = Objects.requireNonNull(returnedAtBranchId, "returnedAtBranchId");
        this.lateFee = Objects.requireNonNull(fee, "fee");
    }

    public void markOverdueNoticeSent() {
        overdueNoticeSent = true;
    }

    private void requireActive(String action) {
        if (!isActive()) {
            throw new InvalidOperationException("Loan " + id + " was already returned on " + returnDate
                    + ", so it cannot be " + action);
        }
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

    public String getPatronId() {
        return patronId;
    }

    public String getBranchId() {
        return branchId;
    }

    public LocalDate getCheckoutDate() {
        return checkoutDate;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    /** The return date, or null while the book is still out. */
    public LocalDate getReturnDate() {
        return returnDate;
    }

    public String getReturnBranchId() {
        return returnBranchId;
    }

    public int getRenewals() {
        return renewals;
    }

    public BigDecimal getLateFee() {
        return lateFee;
    }

    public boolean isOverdueNoticeSent() {
        return overdueNoticeSent;
    }

    @Override
    public boolean equals(Object other) {
        return this == other || (other instanceof Loan loan && id.equals(loan.id));
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }

    @Override
    public String toString() {
        return id + " '" + bookTitle + "' (copy " + copyId + ") to " + patronId + ", due " + dueDate;
    }
}

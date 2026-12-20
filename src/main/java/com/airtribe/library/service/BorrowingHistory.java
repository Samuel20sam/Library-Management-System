package com.airtribe.library.service;

import com.airtribe.library.model.Loan;
import com.airtribe.library.model.Patron;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * A patron's borrowing history on a given day: every loan they ever had, newest first,
 * with the totals the patron screen shows.
 */
public record BorrowingHistory(Patron patron, List<Loan> loans, LocalDate asOf) {

    public BorrowingHistory {
        loans = List.copyOf(loans);
    }

    public List<Loan> activeLoans() {
        return loans.stream().filter(Loan::isActive).toList();
    }

    public List<Loan> overdueLoans() {
        return loans.stream().filter(loan -> loan.isOverdue(asOf)).toList();
    }

    public List<Loan> returnedLoans() {
        return loans.stream().filter(loan -> !loan.isActive()).toList();
    }

    public int totalBorrowed() {
        return loans.size();
    }

    public long returnedLate() {
        return loans.stream().filter(Loan::wasReturnedLate).count();
    }

    public BigDecimal totalLateFees() {
        return loans.stream().map(Loan::getLateFee).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}

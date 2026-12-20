package com.airtribe.library.service;

import com.airtribe.library.model.Loan;
import com.airtribe.library.model.Reservation;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * What happened on a return.
 *
 * @param loan       the closed loan
 * @param daysLate   0 when returned on time
 * @param lateFee    the fee charged (0.00 when on time, or for faculty)
 * @param heldFor    the reservation the returned copy is now held for, or null
 */
public record ReturnReceipt(Loan loan, long daysLate, BigDecimal lateFee, Reservation heldFor) {

    public Optional<Reservation> hold() {
        return Optional.ofNullable(heldFor);
    }

    public boolean wasLate() {
        return daysLate > 0;
    }
}

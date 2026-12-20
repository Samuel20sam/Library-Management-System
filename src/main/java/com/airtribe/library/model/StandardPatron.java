package com.airtribe.library.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;

/** Standard (public) members: 5 books for 21 days, 5.00 a day when late. */
public class StandardPatron extends Patron {

    static final BigDecimal DAILY_FEE = new BigDecimal("5.00");

    public StandardPatron(String id, String name, String email, String phone, LocalDate memberSince,
                          Set<Genre> preferredGenres) {
        super(id, name, email, phone, memberSince, preferredGenres);
    }

    @Override
    public MembershipType getMembershipType() {
        return MembershipType.STANDARD;
    }

    @Override
    public int getMaxActiveLoans() {
        return 5;
    }

    @Override
    public int getLoanPeriodDays() {
        return 21;
    }

    @Override
    public BigDecimal getDailyLateFee() {
        return DAILY_FEE;
    }
}
